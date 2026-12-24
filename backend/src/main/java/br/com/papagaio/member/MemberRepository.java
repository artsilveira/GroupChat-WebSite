package br.com.papagaio.member;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class MemberRepository {
    /** O que os outros membros veem de alguém. */
    record Person(UUID id, String displayName, boolean admin) {}

    private final JdbcClient jdbc;

    MemberRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Ignora maiúsculas e espaços nas pontas, porque o teclado do celular costuma acrescentar os dois. A conversão é
     * feita no Java: com a do PostgreSQL, "caİo" entraria como "caio".
     */
    public Optional<Member> findByUsername(String username) {
        return jdbc.sql("select * from members where lower(username) = :username and left_at is null")
                .param("username", username.strip().toLowerCase(Locale.ROOT))
                .query(Member.class).optional();
    }

    Optional<Member> findById(UUID id) {
        return jdbc.sql("select * from members where id = :id and left_at is null")
                .param("id", id)
                .query(Member.class).optional();
    }

    /** Em ordem alfabética, sem separar acentos e maiúsculas no fim da lista. */
    List<Person> findPeople() {
        return jdbc.sql("""
                select id, display_name, admin from members
                where left_at is null order by display_name collate "pt-x-icu"
                """)
                .query(Person.class).list();
    }

    /** Vazio quando a pessoa saiu do grupo ou trocou de senha depois de entrar. */
    public Optional<Member> findBySession(UUID id, int passwordVersion) {
        return findById(id).filter(member -> member.passwordVersion() == passwordVersion);
    }

    public boolean isAdmin(UUID id) {
        return findById(id).filter(Member::admin).isPresent();
    }

    /** Se todas essas pessoas existem e estão no grupo. */
    public boolean areActive(Set<UUID> ids) {
        return jdbc.sql("select count(*) from members where id in (:ids) and left_at is null")
                .param("ids", ids).query(Integer.class).single() == ids.size();
    }

    boolean isEmpty() {
        return jdbc.sql("select not exists (select from members)").query(Boolean.class).single();
    }

    /** Até o fim da transação, ninguém mais cria nem altera membros. Quem tentar espera. */
    void lockForWriting() {
        jdbc.sql("lock table members in share row exclusive mode").update();
    }

    UUID findOnlyGroupId() {
        return jdbc.sql("select id from groups").query(UUID.class).single();
    }

    void create(UUID groupId, String username, String displayName, String passwordHash, boolean admin) {
        jdbc.sql("""
                insert into members (group_id, username, display_name, password_hash, admin)
                values (:groupId, :username, :displayName, :passwordHash, :admin)""")
                .param("groupId", groupId)
                .param("username", username)
                .param("displayName", displayName)
                .param("passwordHash", passwordHash)
                .param("admin", admin)
                .update();
    }

    void changePassword(UUID id, String passwordHash) {
        jdbc.sql("""
                update members set password_hash = :passwordHash, password_version = password_version + 1
                where id = :id""")
                .param("passwordHash", passwordHash)
                .param("id", id)
                .update();
    }

    /** A linha fica, porque o que a pessoa publicou continua no site com o nome dela. */
    void leave(UUID id) {
        jdbc.sql("update members set left_at = now() where id = :id and left_at is null").param("id", id).update();
    }

    /** Desconecta a pessoa de todos os aparelhos. O Spring Session guarda o id do membro em principal_name. */
    void endSessions(UUID id) {
        jdbc.sql("delete from spring_session where principal_name = :id").param("id", id.toString()).update();
    }
}
