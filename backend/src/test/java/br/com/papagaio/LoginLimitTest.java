package br.com.papagaio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class LoginLimitTest extends IntegrationTest {
    private UUID arthurId;

    @BeforeEach
    void createArthur() {
        arthurId = insertAdmin("arthur");
    }

    @Test
    void fiveMistakesBlockTheUser() throws Exception {
        assertThat(mistakes(5)).containsOnly(401);

        assertThat(statusOf("arthur", "senha-errada")).isEqualTo(429);
        assertThat(statusOf("arthur", PASSWORD)).isEqualTo(429);
    }

    @Test
    void unknownUserIsBlockedToo() throws Exception {
        String unknown = "ninguem-com-este-nome";
        for (int i = 0; i < 5; i++) {
            assertThat(statusOf(unknown, PASSWORD)).isEqualTo(401);
        }

        assertThat(statusOf(unknown, PASSWORD)).isEqualTo(429);
    }

    @Test
    void otherMembersAndOpenSessionsAreNotAffected() throws Exception {
        insertMember("bia");
        Cookie session = login("arthur", PASSWORD).getCookie("session");
        mistakes(6);

        assertThat(statusOf("arthur", PASSWORD)).isEqualTo(429);
        assertThat(me(session).getStatus()).isEqualTo(200);
        assertThat(statusOf("bia", PASSWORD)).isEqualTo(204);
    }

    @Test
    void successClearsTheCount() throws Exception {
        mistakes(4);
        assertThat(statusOf("arthur", PASSWORD)).isEqualTo(204);

        assertThat(mistakes(4)).containsOnly(401);
        assertThat(statusOf("arthur", PASSWORD)).isEqualTo(204);
    }

    @Test
    void emptyPasswordCountsToo() throws Exception {
        for (int i = 0; i < 5; i++) {
            assertThat(statusOf("arthur", "")).isEqualTo(401);
        }

        assertThat(statusOf("arthur", PASSWORD)).isEqualTo(429);
    }

    /** Uma falha não conta, mas também não perdoa os erros anteriores: senão bastaria provocar uma. */
    @Test
    void databaseFailureDoesNotCount() throws Exception {
        mistakes(4);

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

    @Test
    void simultaneousAttemptsRespectTheLimit() {
        List<CompletableFuture<Integer>> attempts = IntStream.range(0, 20)
                .mapToObj(i -> CompletableFuture.supplyAsync(() -> statusOf("arthur", "senha-errada")))
                .toList();

        assertThat(attempts).extracting(CompletableFuture::join)
                .containsOnly(401, 429)
                .filteredOn(status -> status == 401).hasSize(5);
    }

    @Test
    void newPasswordUnblocks() throws Exception {
        Cookie admin = login("arthur", PASSWORD).getCookie("session");
        String link = JsonPath.read(
                send(post("/api/admin/members/" + arthurId + "/new-password").cookie(admin)).getContentAsString(),
                "$.token");
        mistakes(6);

        String newPassword = "outra-senha-comprida";
        send(post("/api/access-links/use").param("token", link).param("username", "").param("password", newPassword));

        assertThat(statusOf("arthur", newPassword)).isEqualTo(204);
    }

    /** O PostgreSQL e o Java discordam sobre a minúscula de "İ". Cada variação daria mais cinco palpites. */
    @Test
    void lookalikeNamesAreNotTheSameUser() throws Exception {
        insertMember("caio");

        assertThat(statusOf("caİo", PASSWORD)).isEqualTo(401);
        assertThat(statusOf("CAIO", PASSWORD)).isEqualTo(204);
    }

    /** O Spring tira estes caracteres antes de conferir a senha. A contagem precisa ver o mesmo nome. */
    @Test
    void invisibleCharactersGiveNoExtraGuesses() throws Exception {
        mistakes(5);

        for (String username : List.of("arthur\u0001", "\u0002arthur", "arthur\t\u0000", "\u2003arthur ")) {
            assertThat(statusOf(username, PASSWORD)).isEqualTo(429);
        }
    }

    private List<Integer> mistakes(int count) {
        return IntStream.range(0, count).mapToObj(i -> statusOf("arthur", "senha-errada")).toList();
    }

    private int statusOf(String username, String password) {
        try {
            return login(username, password).getStatus();
        } catch (Exception failure) {
            throw new IllegalStateException(failure);
        }
    }
}
