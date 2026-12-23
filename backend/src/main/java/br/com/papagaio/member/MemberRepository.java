package br.com.papagaio.member;

import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class MemberRepository {
    private final JdbcClient jdbc;

    MemberRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Ignora maiúsculas e espaços nas pontas, porque o teclado do celular costuma acrescentar os dois. */
    public Optional<Member> findByUsername(String username) {
        return jdbc.sql("select * from members where lower(username) = lower(:username)")
                .param("username", username.strip())
                .query(Member.class).optional();
    }

    Optional<Member> findById(UUID id) {
        return jdbc.sql("select * from members where id = :id").param("id", id).query(Member.class).optional();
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

    /** Desconecta a pessoa de todos os aparelhos. O Spring Session guarda o id do membro em principal_name. */
    void endSessions(UUID id) {
        jdbc.sql("delete from spring_session where principal_name = :id").param("id", id.toString()).update();
    }
}
