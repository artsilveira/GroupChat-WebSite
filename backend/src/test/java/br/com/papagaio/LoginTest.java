package br.com.papagaio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.Cookie;
import java.sql.Connection;
import java.sql.DriverManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@ExtendWith(OutputCaptureExtension.class)
class LoginTest extends IntegrationTest {
    private static final String PASSWORD = "senha-de-teste-comprida";
    private static final String PASSWORD_HASH = new BCryptPasswordEncoder(4).encode(PASSWORD);

    @BeforeEach
    void createMember() {
        insertMember("arthur", PASSWORD_HASH);
    }

    @Test
    void loginOpensASession() throws Exception {
        MockHttpServletResponse login = login("arthur", PASSWORD);

        assertThat(login.getStatus()).isEqualTo(204);
        mvc.perform(get("/api/me").cookie(login.getCookie("session")))
                .andExpect(status().isOk())
                .andExpect(content().json("{\"displayName\": \"arthur\", \"admin\": true}"));
    }

    @Test
    void wrongPasswordIsRefused() throws Exception {
        MockHttpServletResponse login = login("arthur", "senha-errada");

        assertThat(login.getStatus()).isEqualTo(401);
        assertThat(login.getCookie("session")).isNull();
    }

    @Test
    void unknownUserIsRefused() throws Exception {
        MockHttpServletResponse unknown = login("ninguem", PASSWORD);

        assertThat(unknown.getStatus()).isEqualTo(401);
        assertThat(unknown.getContentAsString()).isEqualTo(login("arthur", "senha-errada").getContentAsString());
    }

    @Test
    void usernameIgnoresCaseAndSpaces() throws Exception {
        assertThat(login("Arthur ", PASSWORD).getStatus()).isEqualTo(204);
    }

    @Test
    void passwordAbove72BytesIsRefused() throws Exception {
        assertThat(login("arthur", "a".repeat(73)).getStatus()).isEqualTo(401);
    }

    @Test
    void loginWithoutCsrfIsRefused() throws Exception {
        mvc.perform(post("/api/login").param("username", "arthur").param("password", PASSWORD))
                .andExpect(status().isForbidden());
    }

    @Test
    void cookieIsProtected() throws Exception {
        assertSessionCookieIsProtected(login("arthur", PASSWORD));
    }

    @Test
    void usingTheSiteRenewsTheCookie() throws Exception {
        Cookie session = login("arthur", PASSWORD).getCookie("session");

        MockHttpServletResponse me = me(session);

        assertSessionCookieIsProtected(me);
        assertThat(me.getCookie("session").getValue()).isEqualTo(session.getValue());
    }

    @Test
    void logoutEndsTheSession() throws Exception {
        Cookie session = login("arthur", PASSWORD).getCookie("session");

        assertThat(send(post("/api/logout").cookie(session)).getStatus()).isEqualTo(204);

        assertThat(me(session).getStatus()).isEqualTo(401);
    }

    @Test
    void survivesDroppedConnections() throws Exception {
        Cookie session = login("arthur", PASSWORD).getCookie("session");

        try (Connection outside = DriverManager.getConnection(
                POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())) {
            outside.createStatement().execute(
                    "select pg_terminate_backend(pid) from pg_stat_activity"
                            + " where datname = current_database() and pid <> pg_backend_pid()");
        }
        // O pool confia por meio segundo em uma conexão recém-usada. O Neon só dorme depois de minutos.
        Thread.sleep(600);

        assertThat(me(session).getStatus()).isEqualTo(200);
    }

    @Test
    void unreadableSessionMeansLoggedOut() throws Exception {
        Cookie session = login("arthur", PASSWORD).getCookie("session");
        assertThat(jdbc.sql("update spring_session_attributes set attribute_bytes = '\\x00'").update()).isPositive();

        assertThat(me(session).getStatus()).isEqualTo(401);
    }

    @Test
    void removedMemberIsLoggedOut() throws Exception {
        Cookie session = login("arthur", PASSWORD).getCookie("session");
        jdbc.sql("delete from members").update();

        assertThat(me(session).getStatus()).isEqualTo(401);
    }

    @Test
    void passwordNeverLeaksOnFailure(CapturedOutput output) throws Exception {
        String wrongPassword = "senha-errada-9xq";
        MockHttpServletResponse refused = login("arthur", wrongPassword);

        MockHttpServletResponse failed;
        jdbc.sql("alter table members rename to members_away").update();
        try {
            failed = login("arthur", PASSWORD);
        } finally {
            jdbc.sql("alter table members_away rename to members").update();
        }

        assertThat(refused.getStatus()).isEqualTo(401);
        // 401 diria "senha incorreta" a quem digitou certo.
        assertThat(failed.getStatus()).isEqualTo(503);
        assertThat(refused.getContentAsString() + failed.getContentAsString() + output.getAll())
                .doesNotContain(wrongPassword, PASSWORD);
    }

    @Test
    void anonymousVisitCreatesNoSession() throws Exception {
        mvc.perform(get("/api/csrf")).andExpect(status().isNoContent());
        mvc.perform(get("/api/me")).andExpect(status().isUnauthorized());

        assertThat(jdbc.sql("select count(*) from spring_session").query(Integer.class).single()).isZero();
    }

    private MockHttpServletResponse login(String username, String password) throws Exception {
        return send(post("/api/login").param("username", username).param("password", password));
    }

    private MockHttpServletResponse me(Cookie session) throws Exception {
        return mvc.perform(get("/api/me").cookie(session)).andReturn().getResponse();
    }

    /** Envia como o navegador: busca o token e o devolve no cookie e no cabeçalho. */
    private MockHttpServletResponse send(MockHttpServletRequestBuilder request) throws Exception {
        Cookie token = mvc.perform(get("/api/csrf")).andReturn().getResponse().getCookie("XSRF-TOKEN");
        return mvc.perform(request.cookie(token).header("X-XSRF-TOKEN", token.getValue())).andReturn().getResponse();
    }

    private static void assertSessionCookieIsProtected(MockHttpServletResponse response) {
        assertThat(response.getHeaders("Set-Cookie"))
                .filteredOn(cookie -> cookie.startsWith("session="))
                .singleElement().asString()
                .contains("Max-Age=7776000", "HttpOnly", "Secure", "SameSite=Lax");
    }
}
