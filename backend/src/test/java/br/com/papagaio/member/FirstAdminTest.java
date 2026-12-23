package br.com.papagaio.member;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.awaitility.Awaitility.await;

import br.com.papagaio.IntegrationTest;
import br.com.papagaio.PapagaioApplication;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.sql.Connection;
import java.sql.DriverManager;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.mock.env.MockEnvironment;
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
        Process first = null;
        Process second = null;
        try (Connection holder = DriverManager.getConnection(
                POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())) {
            // Segura a tabela até as duas inicializações estarem esperando por ela.
            holder.setAutoCommit(false);
            holder.createStatement().execute("lock table members in share row exclusive mode");

            first = startSeparateProcess("arthur");
            second = startSeparateProcess("bia");
            await().atMost(Duration.ofSeconds(30))
                    .failFast("uma das inicializações terminou antes da hora", anyStopped(first, second))
                    .until(() -> locksOnMembers("not granted") == 2);
            holder.commit();

            await().atMost(Duration.ofSeconds(10)).until(() -> locksOnMembers("true") == 0);
            assertThat(first.isAlive() && second.isAlive()).isTrue();
        } finally {
            stop(first);
            stop(second);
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

    /** O Spring interpreta "${...}" e "#{...}": trocaria a senha por outra ou falharia mostrando o valor. */
    @ParameterizedTest
    @ValueSource(strings = {"Kq7${vR2}xMw9pLzz", "Kq7#{vR2xMw9pLzz", "Kq7${vR2:xM}w9pLzzQQ"})
    void passwordWithSymbolsIsKeptAsTyped(String password, CapturedOutput output) {
        startApplication("arthur", password).close();

        String hash = jdbc.sql("select password_hash from members").query(String.class).single();
        assertThat(new BCryptPasswordEncoder().matches(password, hash)).isTrue();
        assertThat(output.getAll()).doesNotContain(password);
    }

    private FirstAdmin firstAdmin(String username, String password) {
        var environment = new MockEnvironment()
                .withProperty("ADMIN_USERNAME", username)
                .withProperty("ADMIN_PASSWORD", password);
        return new FirstAdmin(members, new BCryptPasswordEncoder(4), transaction, environment);
    }

    private static ConfigurableApplicationContext startApplication(String adminUsername, String adminPassword) {
        return SpringApplication.run(PapagaioApplication.class, arguments(adminUsername, adminPassword));
    }

    /** Um processo Java à parte, como duas versões do site no ar ao mesmo tempo. */
    private static Process startSeparateProcess(String adminUsername) throws IOException {
        var command = new ArrayList<>(List.of(
                ProcessHandle.current().info().command().orElseThrow(),
                "-cp", System.getProperty("java.class.path"),
                PapagaioApplication.class.getName()));
        command.addAll(List.of(arguments(adminUsername, PASSWORD)));
        return new ProcessBuilder(command)
                .redirectErrorStream(true)
                .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .start();
    }

    private static String[] arguments(String adminUsername, String adminPassword) {
        return new String[] {
            "--server.port=0",
            "--spring.datasource.url=" + POSTGRES.getJdbcUrl(),
            "--spring.datasource.username=" + POSTGRES.getUsername(),
            "--spring.datasource.password=" + POSTGRES.getPassword(),
            "--ADMIN_USERNAME=" + adminUsername,
            "--ADMIN_PASSWORD=" + adminPassword
        };
    }

    private static Callable<Boolean> anyStopped(Process first, Process second) {
        return () -> !first.isAlive() || !second.isAlive();
    }

    private static void stop(Process process) throws InterruptedException {
        if (process != null) {
            process.destroyForcibly().waitFor();
        }
    }

    private int locksOnMembers(String condition) {
        return jdbc.sql("select count(*) from pg_locks where relation = 'members'::regclass and " + condition)
                .query(Integer.class).single();
    }

    private int countMembers() {
        return jdbc.sql("select count(*) from members").query(Integer.class).single();
    }

    private static String stackTraceOf(Throwable failure) {
        var text = new StringWriter();
        failure.printStackTrace(new PrintWriter(text));
        return text.toString();
    }
}
