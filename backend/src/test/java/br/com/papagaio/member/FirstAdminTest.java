package br.com.papagaio.member;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.awaitility.Awaitility.await;

import br.com.papagaio.IntegrationTest;
import br.com.papagaio.PapagaioApplication;
import java.sql.Connection;
import java.sql.DriverManager;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.support.TransactionTemplate;

@ExtendWith(OutputCaptureExtension.class)
class FirstAdminTest extends IntegrationTest {
    private static final String PASSWORD = "senha-de-teste-comprida";

    @Autowired private MemberRepository members;
    @Autowired private TransactionTemplate transaction;

    @Test
    void createsTheAdminWhenThereAreNoMembers() {
        firstAdmin(" Arthur ", PASSWORD).run(null);

        Map<String, Object> member = jdbc.sql("select username, display_name, admin from members").query().singleRow();
        assertThat(member).containsEntry("username", "Arthur")
                .containsEntry("display_name", "Arthur")
                .containsEntry("admin", true);
    }

    @Test
    void ignoresTheVariablesWhenSomeoneExists() {
        insertMember("ana", "hash-da-ana");

        firstAdmin("ana", PASSWORD).run(null);
        firstAdmin("arthur", "curta").run(null);

        assertThat(jdbc.sql("select password_hash from members").query(String.class).list())
                .containsExactly("hash-da-ana");
    }

    @Test
    void doesNothingWithoutTheVariables() {
        firstAdmin("", "").run(null);
        firstAdmin("arthur", "").run(null);
        firstAdmin("", PASSWORD).run(null);

        assertThat(countMembers()).isZero();
    }

    @Test
    void storesOnlyTheHash() {
        firstAdmin("arthur", PASSWORD).run(null);

        assertThat(jdbc.sql("select password_hash from members").query(String.class).single())
                .startsWith("$2").doesNotContain(PASSWORD);
    }

    @Test
    void refusesWeakOrTooLongPasswords() {
        // Cada "ã" ocupa 2 bytes: são 37 caracteres e 74 bytes.
        for (String password : List.of("onze-letras", "ã".repeat(37))) {
            assertThatThrownBy(() -> firstAdmin("arthur", password).run(null))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("ADMIN_PASSWORD");
        }
        assertThat(countMembers()).isZero();
    }

    @Test
    void simultaneousStartsCreateOneAdmin() throws Exception {
        try (Connection holder = DriverManager.getConnection(
                POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())) {
            // Segura a tabela até as duas inicializações estarem esperando por ela.
            holder.setAutoCommit(false);
            holder.createStatement().execute("lock table members in share row exclusive mode");

            var first = CompletableFuture.supplyAsync(() -> startApplication("arthur", PASSWORD));
            var second = CompletableFuture.supplyAsync(() -> startApplication("bia", PASSWORD));
            await().atMost(Duration.ofSeconds(30)).until(() -> startsWaitingForTheTable() == 2);
            holder.commit();

            first.get().close();
            second.get().close();
        }
        assertThat(countMembers()).isOne();
    }

    @Test
    void passwordNeverReachesTheLog(CapturedOutput output) {
        String refused = "curta-9xq";
        Throwable failure = catchThrowable(() -> startApplication("arthur", refused));
        startApplication("arthur", PASSWORD).close();

        assertThat(countMembers()).isOne();
        assertThat(failure).hasStackTraceContaining("ADMIN_PASSWORD");
        assertThat(stackTraceOf(failure)).doesNotContain(refused);
        assertThat(output.getAll()).contains("ADMIN_PASSWORD").doesNotContain(refused, PASSWORD);
    }

    private FirstAdmin firstAdmin(String username, String password) {
        return new FirstAdmin(members, new BCryptPasswordEncoder(4), transaction, username, password);
    }

    /** Uma inicialização completa, com conexões próprias, no mesmo PostgreSQL. */
    private static ConfigurableApplicationContext startApplication(String adminUsername, String adminPassword) {
        return SpringApplication.run(PapagaioApplication.class,
                "--server.port=0",
                "--spring.datasource.url=" + POSTGRES.getJdbcUrl(),
                "--spring.datasource.username=" + POSTGRES.getUsername(),
                "--spring.datasource.password=" + POSTGRES.getPassword(),
                "--ADMIN_USERNAME=" + adminUsername,
                "--ADMIN_PASSWORD=" + adminPassword);
    }

    private int startsWaitingForTheTable() {
        return jdbc.sql("select count(*) from pg_locks where relation = 'members'::regclass and not granted")
                .query(Integer.class).single();
    }

    private int countMembers() {
        return jdbc.sql("select count(*) from members").query(Integer.class).single();
    }

    private static String stackTraceOf(Throwable failure) {
        var text = new java.io.StringWriter();
        failure.printStackTrace(new java.io.PrintWriter(text));
        return text.toString();
    }
}
