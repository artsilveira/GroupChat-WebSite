package br.com.papagaio.member;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class AccessLinkRepository {
    /** O que a página de acesso mostra. Em um convite ainda não há usuário. */
    record Recipient(String name, String username) {}

    record Invite(UUID id, String name, Instant expiresAt) {}

    private final JdbcClient jdbc;

    AccessLinkRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    void createInvite(UUID groupId, String name, String tokenHash) {
        jdbc.sql("""
                insert into access_links (group_id, invited_name, token_hash, expires_at)
                values (:groupId, :name, :tokenHash, now() + interval '7 days')""")
                .param("groupId", groupId)
                .param("name", name)
                .param("tokenHash", tokenHash)
                .update();
    }

    /** Inclui os vencidos, para o administrador saber quem não entrou. */
    List<Invite> findInvites() {
        return jdbc.sql("""
                select id, invited_name as name, expires_at from access_links
                where member_id is null order by invited_name collate "pt-x-icu"
                """)
                .query(Invite.class).list();
    }

    void deleteInvite(UUID id) {
        jdbc.sql("delete from access_links where id = :id and member_id is null").param("id", id).update();
    }

    void deleteNewPasswordLink(UUID memberId) {
        jdbc.sql("delete from access_links where member_id = :memberId").param("memberId", memberId).update();
    }

    /** Cada membro tem no máximo um link: o novo cancela o anterior. */
    void replaceNewPasswordLink(UUID groupId, UUID memberId, String tokenHash) {
        jdbc.sql("""
                insert into access_links (group_id, member_id, token_hash, expires_at)
                values (:groupId, :memberId, :tokenHash, now() + interval '7 days')
                on conflict (member_id) do update
                set token_hash = excluded.token_hash, expires_at = excluded.expires_at""")
                .param("groupId", groupId)
                .param("memberId", memberId)
                .param("tokenHash", tokenHash)
                .update();
    }

    Optional<Recipient> findRecipient(String tokenHash) {
        return jdbc.sql("""
                select coalesce(link.invited_name, member.display_name) as name, member.username
                from access_links link left join members member on member.id = link.member_id
                where link.token_hash = :tokenHash and link.expires_at > now()""")
                .param("tokenHash", tokenHash)
                .query(Recipient.class).optional();
    }

    /** Apaga o link e devolve o que ele dava direito a fazer. De dois pedidos simultâneos, só um recebe. */
    Optional<AccessLink> take(String tokenHash) {
        return jdbc.sql("""
                delete from access_links where token_hash = :tokenHash and expires_at > now()
                returning group_id, member_id, invited_name""")
                .param("tokenHash", tokenHash)
                .query(AccessLink.class).optional();
    }
}
