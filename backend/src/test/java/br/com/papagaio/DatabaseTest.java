package br.com.papagaio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.web.server.context.WebServerInitializedEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

class DatabaseTest extends IntegrationTest {
    @Test
    void migrationCreatesTheGroup() {
        assertThat(jdbc.sql("select name from groups").query(String.class).single()).isEqualTo("Papagaio");
    }

    @Test
    void usernameIsUniqueIgnoringCase() {
        insertMember("ana", "hash");

        assertThatThrownBy(() -> insertMember("ANA", "hash")).isInstanceOf(DuplicateKeyException.class);
    }

    /** Em produção a inicialização é sob demanda, e a migração não pode ficar para o primeiro acesso. */
    @Test
    void lazyStartStillMigrates() {
        jdbc.sql("create database empty_database").update();
        String url = POSTGRES.getJdbcUrl().replace("/" + POSTGRES.getDatabaseName(), "/empty_database");

        SpringApplication.run(PapagaioApplication.class,
                "--server.port=0",
                "--spring.main.lazy-initialization=true",
                "--spring.datasource.url=" + url,
                "--spring.datasource.username=" + POSTGRES.getUsername(),
                "--spring.datasource.password=" + POSTGRES.getPassword(),
                "--ADMIN_USERNAME=", "--ADMIN_PASSWORD=").close();

        var emptyDatabase = JdbcClient.create(
                new DriverManagerDataSource(url, POSTGRES.getUsername(), POSTGRES.getPassword()));
        assertThat(emptyDatabase.sql("select name from groups").query(String.class).single()).isEqualTo("Papagaio");
    }

    /** O Render pode publicar a versão nova assim que a porta abre, no lugar da que estava funcionando. */
    @Test
    void portStaysClosedWithoutTheDatabase() {
        var opened = new AtomicBoolean();
        var application = new SpringApplication(PapagaioApplication.class);
        application.addListeners((ApplicationListener<WebServerInitializedEvent>) event -> opened.set(true));

        assertThatThrownBy(() -> application.run(
                "--server.port=0",
                "--spring.main.lazy-initialization=true",
                "--spring.datasource.url=jdbc:postgresql://localhost:1/sem-banco",
                "--ADMIN_USERNAME=", "--ADMIN_PASSWORD="))
                .hasStackTraceContaining("localhost:1");

        assertThat(opened).isFalse();
    }
}
