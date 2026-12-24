package br.com.papagaio.poll;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class PollRepository {
    /** {@code quote} é a frase de "Quem disse isso?". O código dela, {@code quoteId}, só vem depois de encerrada. */
    record Poll(
            UUID id, UUID authorId, String author, PollKind kind, String question, String quote, UUID quoteId,
            Instant closesAt, boolean open, UUID keptById, String keptBy, Instant keptAt) {}

    public record Choice(UUID pollId, UUID id, String label, UUID memberId) {}

    public record Vote(UUID pollId, UUID optionId, UUID memberId, String voter) {}

    /** O que as regras precisam saber de uma enquete que vai mudar. */
    record Locked(UUID authorId, PollKind kind, boolean open, UUID keptBy) {}

    private static final String SELECT_POLL = """
            select p.id, author_id, author.display_name as author, kind, question, text as quote,
                case when closes_at <= now() then quote_id end as quote_id, closes_at, closes_at > now() as open,
                p.kept_by as kept_by_id, keeper.display_name as kept_by, kept_at
            from polls p
            join members author on author.id = author_id
            left join quotes q on q.id = quote_id
            left join members keeper on keeper.id = p.kept_by
            """;

    private final JdbcClient jdbc;

    PollRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Aparece na prévia do WhatsApp, então não exige login. */
    public Optional<String> findQuestion(UUID id) {
        return jdbc.sql("select question from polls where id = :id").param("id", id).query(String.class).optional();
    }

    Optional<Poll> find(UUID id) {
        return jdbc.sql(SELECT_POLL + "where p.id = :id").param("id", id).query(Poll.class).optional();
    }

    /**
     * As abertas e as que encerraram ou foram guardadas nos últimos 7 dias, da mais nova para a mais antiga. Encerrada,
     * "Quem disse isso?" vira frase.
     */
    List<Poll> findForHome() {
        return jdbc.sql(SELECT_POLL + """
                where closes_at > now()
                    or kind <> 'WHO_SAID' and coalesce(kept_at, closes_at) > now() - interval '7 days'
                order by p.created_at desc""")
                .query(Poll.class).list();
    }

    /** As comuns que alguém guardou e as "Quem do grupo?" com votos suficientes. */
    List<Poll> findForHistory(int minSecretVotes) {
        return jdbc.sql(SELECT_POLL + """
                where closes_at <= now() and (p.kept_by is not null
                    or kind = 'WHO_DESERVES' and (select count(*) from votes where poll_id = p.id) >= :minSecretVotes)
                """)
                .param("minSecretVotes", minSecretVotes).query(Poll.class).list();
    }

    public List<Choice> findChoices(Collection<UUID> polls) {
        return jdbc.sql("""
                select poll_id, o.id, coalesce(label, display_name) as label, member_id
                from poll_options o left join members m on m.id = member_id
                where poll_id in (:polls) order by position""")
                .param("polls", polls).query(Choice.class).list();
    }

    public List<Vote> findVotes(Collection<UUID> polls) {
        return jdbc.sql("""
                select poll_id, option_id, member_id, display_name as voter
                from votes join members m on m.id = member_id
                where poll_id in (:polls) order by display_name collate "pt-x-icu"
                """)
                .param("polls", polls).query(Vote.class).list();
    }

    /**
     * Até o fim da transação, ninguém mais vota, edita ou encerra esta enquete. Quem tentar espera e já vê o que mudou.
     * O prazo usa clock_timestamp() porque now() fica parado no início da transação, antes da espera.
     */
    Optional<Locked> lock(UUID id) {
        return jdbc.sql("""
                select author_id, kind, closes_at > clock_timestamp() as open, kept_by
                from polls where id = :id for update""")
                .param("id", id).query(Locked.class).optional();
    }

    UUID create(UUID author, PollKind kind, String question) {
        return jdbc.sql("""
                insert into polls (group_id, author_id, kind, question)
                select group_id, id, :kind, :question from members where id = :author returning id""")
                .param("author", author).param("kind", kind.name()).param("question", question)
                .query(UUID.class).single();
    }

    /** "Quem disse isso?", com as pessoas em ordem alfabética, para a posição não entregar a resposta. */
    public UUID createWhoSaid(UUID author, UUID quote, Set<UUID> people) {
        UUID poll = jdbc.sql("""
                insert into polls (group_id, author_id, kind, question, quote_id)
                select group_id, id, 'WHO_SAID', 'Quem disse isso?', :quote from members where id = :author
                returning id""")
                .param("author", author).param("quote", quote).query(UUID.class).single();
        jdbc.sql("""
                insert into poll_options (poll_id, position, member_id)
                select :poll, row_number() over (order by display_name collate "pt-x-icu"), id
                from members where id in (:people)""")
                .param("poll", poll).param("people", people).update();
        return poll;
    }

    void addOptions(UUID poll, List<String> labels) {
        for (int position = 0; position < labels.size(); position++) {
            jdbc.sql("insert into poll_options (poll_id, position, label) values (:poll, :position, :label)")
                    .param("poll", poll).param("position", position).param("label", labels.get(position)).update();
        }
    }

    /** Todos do grupo, em ordem alfabética. */
    void addMembersAsOptions(UUID poll) {
        jdbc.sql("""
                insert into poll_options (poll_id, position, member_id)
                select p.id, row_number() over (order by display_name collate "pt-x-icu"), m.id
                from polls p join members m using (group_id)
                where p.id = :poll and left_at is null""")
                .param("poll", poll).update();
    }

    void removeOptions(UUID poll) {
        jdbc.sql("delete from poll_options where poll_id = :poll").param("poll", poll).update();
    }

    void changeQuestion(UUID poll, String question) {
        jdbc.sql("update polls set question = :question where id = :poll")
                .param("poll", poll).param("question", question).update();
    }

    boolean hasVotes(UUID poll) {
        return jdbc.sql("select exists (select from votes where poll_id = :poll)")
                .param("poll", poll).query(Boolean.class).single();
    }

    /** Registra ou troca o voto. Falso se a opção não for desta enquete. */
    boolean vote(UUID poll, UUID member, UUID option) {
        return jdbc.sql("""
                insert into votes (poll_id, member_id, option_id)
                select poll_id, :member, id from poll_options where poll_id = :poll and id = :option
                on conflict (poll_id, member_id) do update set option_id = excluded.option_id""")
                .param("poll", poll).param("member", member).param("option", option).update() == 1;
    }

    void close(UUID poll) {
        jdbc.sql("update polls set closes_at = clock_timestamp() where id = :poll").param("poll", poll).update();
    }

    /** Se alguém já guardou, fica o nome de quem guardou primeiro. */
    void keep(UUID poll, UUID member) {
        jdbc.sql("update polls set kept_by = :member, kept_at = now() where id = :poll and kept_by is null")
                .param("poll", poll).param("member", member).update();
    }

    void undoKeep(UUID poll) {
        jdbc.sql("update polls set kept_by = null, kept_at = null where id = :poll").param("poll", poll).update();
    }

    /**
     * Quem apaga uma frase espera primeiro pela enquete dela, como quem apaga a enquete. Na mesma ordem, um nunca trava
     * o outro.
     */
    public void lockWhoSaid(UUID quote) {
        jdbc.sql("select from polls where quote_id = :quote for update").param("quote", quote).query().listOfRows();
    }

    /** Em "Quem disse isso?", a frase vai junto. */
    void delete(UUID poll) {
        jdbc.sql("delete from quotes where id = (select quote_id from polls where id = :poll)")
                .param("poll", poll).update();
        jdbc.sql("delete from polls where id = :poll").param("poll", poll).update();
    }
}
