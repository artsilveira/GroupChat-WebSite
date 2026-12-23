package br.com.papagaio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatException;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

class LoginLimitTest extends IntegrationTest {
    private UUID arthurId;

    @BeforeEach
    void createArthur() {
        arthurId = insertAdmin("arthur");
    }

    /** Quem erra de propósito bloqueia a própria rede, e não a conta da pessoa. */
    @Test
    void strangerCannotBlockAnAccount() {
        String stranger = "198.51.100.7";
        for (int i = 0; i < 50; i++) {
            statusFrom(stranger, "arthur", "senha-errada");
        }

        assertThat(statusFrom(stranger, "arthur", PASSWORD)).isEqualTo(429);
        assertThat(statusOf("arthur", PASSWORD)).isEqualTo(204);
    }

    @Test
    void fullTableDoesNotStopAnyone() {
        for (int i = 0; i < 10_000; i++) {
            loginAttempts.register("registro" + i);
        }

        assertThat(statusOf("arthur", PASSWORD)).isEqualTo(204);
    }

    @Test
    void tenMistakesBlockTheAddress() {
        assertThat(mistakes(10)).containsOnly(401);

        assertThat(statusOf("arthur", "senha-errada")).isEqualTo(429);
        assertThat(statusOf("arthur", PASSWORD)).isEqualTo(429);
    }

    /** Também vale para quem não existe, para não revelar quem existe. */
    @Test
    void changingTheUserGivesNoExtraGuesses() {
        for (int i = 0; i < 10; i++) {
            assertThat(statusOf("inventado" + i, PASSWORD)).isEqualTo(401);
        }

        assertThat(statusOf("inventado", PASSWORD)).isEqualTo(429);
        assertThat(statusOf("arthur", PASSWORD)).isEqualTo(429);
    }

    @Test
    void forgedHeadersGiveNoExtraGuesses() throws Exception {
        for (int i = 0; i < 10; i++) {
            String forged = "192.0.2." + i;
            assertThat(send(mistake()
                            .header("X-Forwarded-For", forged)
                            .header("Forwarded", "for=" + forged)
                            .header("True-Client-IP", forged)).getStatus())
                    .isEqualTo(401);
        }

        assertThat(send(mistake().header("X-Forwarded-For", "192.0.2.99")).getStatus()).isEqualTo(429);
    }

    /** Sem saber de quem é o pedido, todos contam juntos, para o cliente não escolher como é contado. */
    @Test
    void requestsWithoutAValidAddressCountTogether() throws Exception {
        for (int i = 0; i < 5; i++) {
            assertThat(sendDirectly(mistake().header("X-Forwarded-For", "192.0.2." + i)).getStatus()).isEqualTo(401);
            assertThat(sendFrom("inválido" + i, mistake()).getStatus()).isEqualTo(401);
        }

        assertThat(sendDirectly(mistake().header("X-Forwarded-For", "192.0.2.99")).getStatus()).isEqualTo(429);
        assertThat(statusOf("arthur", PASSWORD)).isEqualTo(204);
    }

    @Test
    void openSessionsAreNotAffected() throws Exception {
        Cookie session = login("arthur", PASSWORD).getCookie("session");
        mistakes(11);

        assertThat(statusOf("arthur", PASSWORD)).isEqualTo(429);
        assertThat(me(session).getStatus()).isEqualTo(200);
    }

    @Test
    void successDoesNotCount() {
        for (int i = 0; i < 11; i++) {
            assertThat(statusOf("arthur", PASSWORD)).isEqualTo(204);
        }
    }

    /** Senão um membro entraria na própria conta entre os palpites para continuar tentando. */
    @Test
    void successDoesNotForgiveMistakes() {
        mistakes(9);
        assertThat(statusOf("arthur", PASSWORD)).isEqualTo(204);

        assertThat(mistakes(2)).containsExactly(401, 429);
    }

    @Test
    void emptyPasswordCountsToo() {
        for (int i = 0; i < 10; i++) {
            assertThat(statusOf("arthur", "")).isEqualTo(401);
        }

        assertThat(statusOf("arthur", PASSWORD)).isEqualTo(429);
    }

    /** Uma falha não conta, mas também não perdoa os erros anteriores: senão bastaria provocar uma. */
    @Test
    void databaseFailureDoesNotCount() {
        mistakes(9);

        jdbc.sql("alter table members rename to members_away").update();
        try {
            for (int i = 0; i < 5; i++) {
                assertThat(statusOf("arthur", PASSWORD)).isEqualTo(503);
            }
        } finally {
            jdbc.sql("alter table members_away rename to members").update();
        }

        assertThat(mistakes(2)).containsExactly(401, 429);
    }

    /** Com um cookie no navegador, a falha vem antes, ao buscar a sessão, e vira uma exceção em vez de 503. */
    @Test
    void sessionFailureDoesNotCount() throws Exception {
        Cookie session = login("arthur", PASSWORD).getCookie("session");
        mistakes(9);

        jdbc.sql("alter table spring_session rename to sessions_away").update();
        try {
            for (int i = 0; i < 5; i++) {
                assertThatException().isThrownBy(() -> send(mistake().cookie(session)));
            }
        } finally {
            jdbc.sql("alter table sessions_away rename to spring_session").update();
        }

        assertThat(mistakes(2)).containsExactly(401, 429);
    }

    @Test
    void simultaneousAttemptsRespectTheLimit() {
        List<CompletableFuture<Integer>> attempts = IntStream.range(0, 30)
                .mapToObj(i -> CompletableFuture.supplyAsync(() -> statusOf("arthur", "senha-errada")))
                .toList();

        assertThat(attempts).extracting(CompletableFuture::join)
                .containsOnly(401, 429)
                .filteredOn(status -> status == 401).hasSize(10);
    }

    @Test
    void newPasswordUnblocks() throws Exception {
        Cookie admin = login("arthur", PASSWORD).getCookie("session");
        String link = JsonPath.read(
                send(post("/api/admin/members/" + arthurId + "/new-password").cookie(admin)).getContentAsString(),
                "$.token");
        mistakes(11);

        String newPassword = "outra-senha-comprida";
        send(post("/api/access-links/use").param("token", link).param("username", "").param("password", newPassword));

        assertThat(statusOf("arthur", newPassword)).isEqualTo(204);
    }

    /** O PostgreSQL e o Java discordam sobre a minúscula de "İ". Só a do Java é usada. */
    @Test
    void lookalikeNamesAreNotTheSameUser() throws Exception {
        insertMember("caio");

        assertThat(statusOf("caİo", PASSWORD)).isEqualTo(401);
        assertThat(statusOf("CAIO", PASSWORD)).isEqualTo(204);
    }

    private List<Integer> mistakes(int count) {
        return IntStream.range(0, count).mapToObj(i -> statusOf("arthur", "senha-errada")).toList();
    }

    private static MockHttpServletRequestBuilder mistake() {
        return post("/api/login").param("username", "arthur").param("password", "senha-errada");
    }

    private int statusOf(String username, String password) {
        return statusFrom(ADDRESS, username, password);
    }

    private int statusFrom(String address, String username, String password) {
        try {
            return sendFrom(address, post("/api/login").param("username", username).param("password", password))
                    .getStatus();
        } catch (Exception failure) {
            throw new IllegalStateException(failure);
        }
    }
}
