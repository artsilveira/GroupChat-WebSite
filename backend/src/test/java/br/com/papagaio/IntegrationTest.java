package br.com.papagaio;

import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** Sobe a aplicação inteira com um PostgreSQL de verdade, compartilhado por todas as classes de teste. */
@SpringBootTest(properties = {"ADMIN_USERNAME=", "ADMIN_PASSWORD="})
// Sem a impressão das falhas, que mostraria a senha enviada e confundiria os testes de vazamento.
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
public abstract class IntegrationTest {
    @ServiceConnection
    protected static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

    static {
        POSTGRES.start();
    }

    @Autowired protected MockMvc mvc;
    @Autowired protected JdbcClient jdbc;

    @BeforeEach
    void clearDatabase() {
        jdbc.sql("truncate members, spring_session cascade").update();
    }

    protected UUID insertMember(String username, String passwordHash) {
        return jdbc.sql("""
                insert into members (group_id, username, display_name, password_hash, admin)
                select id, :username, :username, :hash, true from groups returning id""")
                .param("username", username).param("hash", passwordHash)
                .query(UUID.class).single();
    }
}
