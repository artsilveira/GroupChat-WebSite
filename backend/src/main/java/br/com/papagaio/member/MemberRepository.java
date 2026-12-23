package br.com.papagaio.member;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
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
     * feita só aqui: a do PostgreSQL é diferente, e o limite de tentativas veria dois nomes onde o banco vê um.
     */
    static String normalize(String username) {
        return username.strip().toLowerCase(Locale.ROOT);
    }

    public Optional<Member> findByUsername(String username) {
        return jdbc.sql("select * from members where lower(username) = :username and left_at is null")
                .param("username", normalize(username))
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

    /** Recebe o nome da autenticação, que é o id do membro, ou outro texto para quem não entrou. */
    public boolean isAdmin(String id) {
        return jdbc.sql("select exists (select from members where id::text = :id and admin and left_at is null)")
                .param("id", id)
                .query(Boolean.class).single();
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
        jdbc.sql("update members set password_hash = :passwordHash where id = :id")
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
