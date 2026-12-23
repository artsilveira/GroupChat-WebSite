package br.com.papagaio.member;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import br.com.papagaio.IntegrationTest;
import jakarta.servlet.http.Cookie;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.assertj.core.util.Throwables;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mock.web.MockHttpServletResponse;

@ExtendWith(OutputCaptureExtension.class)
class AccessLinkTest extends IntegrationTest {
    private static final String NEW_PASSWORD = "outra-senha-comprida";

    @Autowired private AccessLinkService accessLinks;
    @Autowired private MemberRepository members;

    @BeforeEach
    void createAdmin() {
        insertMember("arthur", PASSWORD_HASH);
    }

    @Test
    void inviteCreatesAMember() throws Exception {
        String token = invite("Ana");

        assertThat(check(token).getContentAsString()).isEqualTo("{\"name\":\"Ana\",\"username\":null}");
        assertThat(use(token, " ana ", NEW_PASSWORD).getStatus()).isEqualTo(204);

        Cookie session = login("ana", NEW_PASSWORD).getCookie("session");
        assertThat(me(session).getContentAsString()).isEqualTo("{\"displayName\":\"Ana\",\"admin\":false}");
    }

    @Test
    void linkWorksOnlyOnce() throws Exception {
        String token = invite("Ana");
        use(token, "ana", NEW_PASSWORD);

        assertThat(use(token, "outra", NEW_PASSWORD).getStatus()).isEqualTo(404);
        assertThat(usernames()).containsExactly("ana", "arthur");
    }

    /** O WhatsApp visita o endereço antes da pessoa, para montar a prévia. */
    @Test
    void openingTheLinkDoesNotSpendIt() throws Exception {
        String token = invite("Ana");

        assertThat(mvc.perform(get("/acesso")).andReturn().getResponse().getStatus()).isEqualTo(200);
        assertThat(check(token).getStatus()).isEqualTo(200);
        assertThat(check(token).getStatus()).isEqualTo(200);

        assertThat(use(token, "ana", NEW_PASSWORD).getStatus()).isEqualTo(204);
    }

    @Test
    void simultaneousUsesCreateOneMember() throws Exception {
        String token = invite("Ana");
        CompletableFuture<Integer> first;
        CompletableFuture<Integer> second;
        try (Connection holder = DriverManager.getConnection(
                POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())) {
            // Segura o convite até os dois pedidos estarem esperando por ele.
            holder.setAutoCommit(false);
            holder.createStatement().execute("select from access_links for update");
            first = useInBackground(token, "ana");
            second = useInBackground(token, "bia");
            await().atMost(Duration.ofSeconds(10)).until(() -> waitingForLocks() == 2);
            holder.commit();
        }

        assertThat(List.of(first.get(), second.get())).containsExactlyInAnyOrder(204, 404);
        assertThat(usernames()).hasSize(2);
    }

    @Test
    void takenUsernameKeepsTheLink() throws Exception {
        String token = invite("Ana");

        assertThat(use(token, " ARTHUR", NEW_PASSWORD).getStatus()).isEqualTo(409);
        assertThat(use(token, "ana", NEW_PASSWORD).getStatus()).isEqualTo(204);
    }

    @Test
    void expiredAndUnknownLinksLookTheSame() throws Exception {
        String expired = invite("Ana");
        jdbc.sql("update access_links set expires_at = now()").update();

        for (String token : List.of(expired, "codigo-inventado", "")) {
            for (MockHttpServletResponse response : List.of(check(token), use(token, "ana", NEW_PASSWORD))) {
                assertThat(response.getStatus()).isEqualTo(404);
                assertThat(response.getContentAsString()).isEmpty();
            }
        }
        assertThat(usernames()).containsExactly("arthur");
    }

    @Test
    void linksLastSevenDays() {
        invite("Ana");
        accessLinks.newPassword(members.findByUsername("arthur").orElseThrow());

        assertThat(jdbc.sql("""
                select count(*) from access_links
                where expires_at between now() + interval '7 days' - interval '1 minute' and now() + interval '7 days'""")
                .query(Integer.class).single()).isEqualTo(2);
    }

    @Test
    void simplePhraseIsAccepted() throws Exception {
        String phrase = "arara azul no telhado";

        assertThat(use(invite("Ana"), "ana", phrase).getStatus()).isEqualTo(204);
        assertThat(login("ana", phrase).getStatus()).isEqualTo(204);
    }

    @Test
    void invalidCredentialsAreRefused() throws Exception {
        String token = invite("Ana");

        // Cada "ã" ocupa 2 bytes: são 37 caracteres e 74 bytes.
        for (String password : List.of("", "onze-letras", "a".repeat(73), "ã".repeat(37))) {
            assertThat(use(token, "ana", password).getStatus()).as(password).isEqualTo(400);
        }
        for (String username : List.of("", "a", "joão", "ana maria", "a".repeat(31))) {
            assertThat(use(token, username, NEW_PASSWORD).getStatus()).as(username).isEqualTo(400);
        }
        assertThat(use(token, "ana", NEW_PASSWORD).getStatus()).isEqualTo(204);
    }

    @Test
    void newPasswordEndsEverySession() throws Exception {
        Cookie phone = login("arthur", PASSWORD).getCookie("session");
        Cookie computer = login("arthur", PASSWORD).getCookie("session");

        assertThat(use(newPassword("arthur"), "", NEW_PASSWORD).getStatus()).isEqualTo(204);

        assertThat(me(phone).getStatus()).isEqualTo(401);
        assertThat(me(computer).getStatus()).isEqualTo(401);
        assertThat(login("arthur", PASSWORD).getStatus()).isEqualTo(401);
        assertThat(login("arthur", NEW_PASSWORD).getStatus()).isEqualTo(204);
    }

    @Test
    void newPasswordChangesOnlyThePassword() throws Exception {
        insertMember("bia", PASSWORD_HASH);
        Cookie bia = login("bia", PASSWORD).getCookie("session");
        String token = newPassword("arthur");
        assertThat(check(token).getContentAsString()).isEqualTo("{\"name\":\"arthur\",\"username\":\"arthur\"}");

        use(token, "outro-nome", NEW_PASSWORD);

        assertThat(jdbc.sql("select username, display_name, admin from members order by username").query().listOfRows())
                .containsExactly(
                        Map.of("username", "arthur", "display_name", "arthur", "admin", true),
                        Map.of("username", "bia", "display_name", "bia", "admin", true));
        assertThat(me(bia).getStatus()).isEqualTo(200);
        assertThat(login("bia", PASSWORD).getStatus()).isEqualTo(204);
    }

    @Test
    void newLinkReplacesThePrevious() throws Exception {
        String previous = newPassword("arthur");
        String current = newPassword("arthur");

        assertThat(check(previous).getStatus()).isEqualTo(404);
        assertThat(check(current).getStatus()).isEqualTo(200);
    }

    @Test
    void linkResponsesAreNeverStored() throws Exception {
        String token = invite("Ana");

        for (MockHttpServletResponse response : List.of(
                check(token),
                check("codigo-inventado"),
                use(token, "ana", "curta"),
                use(token, "arthur", NEW_PASSWORD),
                use(token, "ana", NEW_PASSWORD),
                use(token, "ana", NEW_PASSWORD))) {
            assertThat(response.getHeader("Cache-Control")).contains("no-store");
            assertThat(response.getHeader("Referrer-Policy")).isEqualTo("no-referrer");
        }
    }

    @Test
    void databaseStoresOnlyTheHash() {
        String token = invite("Ana");

        assertThat(token).matches("[0-9a-f]{64}");
        assertThat(jdbc.sql("select access_links::text from access_links").query(String.class).single())
                .contains("Ana").doesNotContain(token);
    }

    @Test
    void secretsNeverLeak(CapturedOutput output) throws Exception {
        String token = newPassword("arthur");
        String refusedPassword = "curta-9xq";
        String refused = use(token, "", refusedPassword).getContentAsString();

        // Sem a tabela de sessões, a troca falha no meio da transação.
        Throwable failure;
        jdbc.sql("alter table spring_session rename to spring_session_away").update();
        try {
            failure = catchThrowable(() -> use(token, "", NEW_PASSWORD));
        } finally {
            jdbc.sql("alter table spring_session_away rename to spring_session").update();
        }

        assertThat(failure).hasStackTraceContaining("spring_session");
        assertThat(refused + Throwables.getStackTrace(failure) + output.getAll())
                .doesNotContain(token, refusedPassword, NEW_PASSWORD);
        assertThat(login("arthur", PASSWORD).getStatus()).as("a troca foi desfeita").isEqualTo(204);
        assertThat(use(token, "", NEW_PASSWORD).getStatus()).isEqualTo(204);
    }

    @Test
    void administratorRecoversAccess() throws Exception {
        Cookie phone = login("arthur", PASSWORD).getCookie("session");
        Cookie computer = login("arthur", PASSWORD).getCookie("session");

        String token = recoverAdministrator();
        assertThat(use(token, "", NEW_PASSWORD).getStatus()).isEqualTo(204);

        assertThat(me(phone).getStatus()).isEqualTo(401);
        assertThat(me(computer).getStatus()).isEqualTo(401);
        assertThat(login("arthur", PASSWORD).getStatus()).isEqualTo(401);
        MockHttpServletResponse login = login("arthur", NEW_PASSWORD);
        assertThat(login.getStatus()).isEqualTo(204);
        assertThat(me(login.getCookie("session")).getContentAsString())
                .isEqualTo("{\"displayName\":\"arthur\",\"admin\":true}");
        assertThat(use(token, "", NEW_PASSWORD).getStatus()).isEqualTo(404);
    }

    @Test
    void recoveryLinkExpiresAndIsReplaced() throws Exception {
        String previous = recoverAdministrator();
        String current = recoverAdministrator();
        assertThat(check(previous).getStatus()).isEqualTo(404);
        assertThat(check(current).getStatus()).isEqualTo(200);

        jdbc.sql("update access_links set expires_at = expires_at - interval '1 hour'").update();
        assertThat(check(current).getStatus()).isEqualTo(404);
    }

    /** Executa o arquivo como está, para a instrução do README nunca ficar errada. */
    private String recoverAdministrator() throws IOException {
        String sql = Files.readString(Path.of("../docs/recuperar-administrador.sql"));
        String endOfLink = jdbc.sql(sql).query(String.class).single();
        assertThat(endOfLink).startsWith("/acesso#");
        return endOfLink.substring("/acesso#".length());
    }

    private String invite(String name) {
        return accessLinks.invite(jdbc.sql("select id from groups").query(UUID.class).single(), name);
    }

    private String newPassword(String username) {
        return accessLinks.newPassword(members.findByUsername(username).orElseThrow());
    }

    private MockHttpServletResponse check(String token) throws Exception {
        return send(post("/api/access-links/check").param("token", token));
    }

    private MockHttpServletResponse use(String token, String username, String password) throws Exception {
        return send(post("/api/access-links/use")
                .param("token", token).param("username", username).param("password", password));
    }

    private CompletableFuture<Integer> useInBackground(String token, String username) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return use(token, username, NEW_PASSWORD).getStatus();
            } catch (Exception failure) {
                throw new IllegalStateException(failure);
            }
        });
    }

    private int waitingForLocks() {
        return jdbc.sql("select count(*) from pg_stat_activity where wait_event_type = 'Lock'")
                .query(Integer.class).single();
    }

    private List<String> usernames() {
        return jdbc.sql("select username from members order by username").query(String.class).list();
    }
}
