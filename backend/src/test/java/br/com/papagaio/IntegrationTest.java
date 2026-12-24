package br.com.papagaio;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import br.com.papagaio.member.LoginAttempts;
import jakarta.servlet.http.Cookie;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** Sobe a aplicação inteira com um PostgreSQL de verdade, compartilhado por todas as classes de teste. */
@SpringBootTest(properties = {"ADMIN_USERNAME=", "ADMIN_PASSWORD=", "papagaio.public-url=https://oficial.test"})
// Sem a impressão das falhas, que mostraria a senha enviada e confundiria os testes de vazamento.
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
public abstract class IntegrationTest {
    protected static final String PASSWORD = "senha-de-teste-comprida";
    /** O endereço de rede de quem envia, quando o teste não escolhe outro. */
    protected static final String ADDRESS = "203.0.113.1";
    protected static final String PASSWORD_HASH = new BCryptPasswordEncoder(4).encode(PASSWORD);

    @ServiceConnection
    protected static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine");

    static {
        POSTGRES.start();
    }

    @Autowired protected MockMvc mvc;
    @Autowired protected JdbcClient jdbc;
    @Autowired protected LoginAttempts loginAttempts;

    /** O banco e a aplicação são os mesmos para todos os testes. */
    @BeforeEach
    void clearSharedState() {
        loginAttempts.clear(ADDRESS);
        jdbc.sql("truncate members, spring_session cascade").update();
    }

    protected UUID insertAdmin(String username) {
        return insertMember(username, true);
    }

    protected UUID insertMember(String username) {
        return insertMember(username, false);
    }

    /** O nome exibido é igual ao usuário, e a senha é {@link #PASSWORD}. */
    private UUID insertMember(String username, boolean admin) {
        return jdbc.sql("""
                insert into members (group_id, username, display_name, password_hash, admin)
                select id, :username, :username, :hash, :admin from groups returning id""")
                .param("username", username).param("hash", PASSWORD_HASH).param("admin", admin)
                .query(UUID.class).single();
    }

    /** Quantos pedidos estão parados, esperando outra transação terminar. */
    protected int waitingForLocks() {
        return jdbc.sql("select count(*) from pg_stat_activity where wait_event_type = 'Lock'")
                .query(Integer.class).single();
    }

    protected MockHttpServletResponse login(String username, String password) throws Exception {
        return send(post("/api/login").param("username", username).param("password", password));
    }

    protected MockHttpServletResponse me(Cookie session) throws Exception {
        return mvc.perform(get("/api/me").cookie(session)).andReturn().getResponse();
    }

    protected MockHttpServletResponse send(MockHttpServletRequestBuilder request) throws Exception {
        return sendFrom(ADDRESS, request);
    }

    /** Envia como a Cloudflare, que informa o endereço de quem fez o pedido. */
    protected MockHttpServletResponse sendFrom(String address, MockHttpServletRequestBuilder request)
            throws Exception {
        return sendDirectly(request.header("CF-Connecting-IP", address));
    }

    /** Envia como o navegador: busca o token e o devolve no cookie e no cabeçalho. */
    protected MockHttpServletResponse sendDirectly(MockHttpServletRequestBuilder request) throws Exception {
        Cookie token = mvc.perform(get("/api/csrf")).andReturn().getResponse().getCookie("XSRF-TOKEN");
        return mvc.perform(request.cookie(token).header("X-XSRF-TOKEN", token.getValue())).andReturn().getResponse();
    }
}
