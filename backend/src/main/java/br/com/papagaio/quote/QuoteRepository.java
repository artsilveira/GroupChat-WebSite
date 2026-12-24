package br.com.papagaio.quote;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Tudo aqui só enxerga frases já reveladas. Com a pergunta aberta, é como se a frase não existisse. */
@Repository
class QuoteRepository {
    record Quote(
            UUID id, String text, UUID saidById, String saidBy, UUID keptById, String keptBy, Instant keptAt,
            String context, LocalDate saidOn, boolean yearOnly, UUID pollId, boolean seen) {

        boolean canBeDeletedBy(UUID member, boolean admin) {
            return admin || member.equals(saidById) || member.equals(keptById);
        }
    }

    record Reaction(UUID quoteId, UUID memberId, String person, ReactionKind kind) {}

    /** O que uma pessoa escreve ao guardar uma frase. */
    record NewQuote(String text, UUID saidBy, String context, LocalDate saidOn, boolean yearOnly) {}

    private static final String IS_REVEALED =
            "not exists (select from polls where quote_id = q.id and closes_at > now())";

    private static final String SELECT_QUOTE = """
            select q.id, text, said_by as said_by_id, said.display_name as said_by, q.kept_by as kept_by_id,
                keeper.display_name as kept_by, coalesce(closes_at, q.created_at) as kept_at,
                context, said_on, year_only, p.id as poll_id, seen
            from quotes q
            join members said on said.id = said_by
            join members keeper on keeper.id = q.kept_by
            left join polls p on p.quote_id = q.id
            where\s""" + IS_REVEALED;

    private final JdbcClient jdbc;

    QuoteRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    Optional<Quote> find(UUID id) {
        return jdbc.sql(SELECT_QUOTE + " and q.id = :id").param("id", id).query(Quote.class).optional();
    }

    List<Quote> findAll() {
        return jdbc.sql(SELECT_QUOTE).query(Quote.class).list();
    }

    /** As reveladas nos últimos 7 dias e as que a pessoa disse e ainda não abriu. */
    List<Quote> findForHome(UUID viewer) {
        return jdbc.sql(SELECT_QUOTE + """
                 and (coalesce(closes_at, q.created_at) > now() - interval '7 days'
                    or said_by = :viewer and not seen)
                order by kept_at desc""")
                .param("viewer", viewer).query(Quote.class).list();
    }

    List<Reaction> findReactions(Collection<UUID> quotes) {
        return jdbc.sql("""
                select quote_id, member_id, display_name as person, kind
                from reactions join members m on m.id = member_id
                where quote_id in (:quotes) order by display_name collate "pt-x-icu"
                """)
                .param("quotes", quotes).query(Reaction.class).list();
    }

    /** Quem guarda a própria frase já a viu. */
    UUID create(UUID keeper, NewQuote quote) {
        return jdbc.sql("""
                insert into quotes (group_id, said_by, kept_by, text, context, said_on, year_only, seen)
                select group_id, :saidBy, id, :text, :context, :saidOn, :yearOnly, id = :saidBy from members where id = :keeper
                returning id""")
                .param("keeper", keeper)
                .param("saidBy", quote.saidBy())
                .param("text", quote.text())
                .param("context", quote.context())
                .param("saidOn", quote.saidOn())
                .param("yearOnly", quote.yearOnly())
                .query(UUID.class).single();
    }

    /** Registra ou troca a reação. Falso se a frase não existe, inclusive se foi apagada enquanto a pessoa reagia. */
    boolean react(UUID quote, UUID member, ReactionKind kind) {
        return jdbc.sql("""
                insert into reactions (quote_id, member_id, kind)
                select id, :member, :kind from quotes q where id = :quote and %s for key share
                on conflict (quote_id, member_id) do update set kind = excluded.kind""".formatted(IS_REVEALED))
                .param("quote", quote).param("member", member).param("kind", kind.name()).update() == 1;
    }

    void removeReaction(UUID quote, UUID member) {
        jdbc.sql("delete from reactions where quote_id = :quote and member_id = :member")
                .param("quote", quote).param("member", member).update();
    }

    /** Quem disse abriu a frase. Para qualquer outra pessoa, não muda nada. */
    void markSeen(UUID quote, UUID member) {
        jdbc.sql("update quotes q set seen = true where id = :quote and said_by = :member and " + IS_REVEALED)
                .param("quote", quote).param("member", member).update();
    }

    /** Falso se outra pessoa apagou antes. */
    boolean delete(UUID quote) {
        return jdbc.sql("delete from quotes where id = :quote").param("quote", quote).update() == 1;
    }
}
