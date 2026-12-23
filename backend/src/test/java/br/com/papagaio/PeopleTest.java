package br.com.papagaio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

class PeopleTest extends IntegrationTest {
    private UUID adminId;
    private Cookie admin;

    @BeforeEach
    void loginAsAdmin() throws Exception {
        adminId = insertAdmin("Caio");
        admin = login("caio", PASSWORD).getCookie("session");
    }

    @Test
    void listShowsActiveMembersInOrder() throws Exception {
        insertMember("bia");
        insertMember("Álvaro");
        remove(insertMember("Davi"));
        invite("Eva");

        assertThat(namesIn("/api/members", "displayName")).containsExactly("Álvaro", "bia", "Caio");
    }

    @Test
    void listShowsNoPrivateData() throws Exception {
        List<Map<String, Object>> members = read(asAdmin(get("/api/members")), "$");

        assertThat(members).containsExactly(Map.of("id", adminId.toString(), "displayName", "Caio", "admin", true));
    }

    @ParameterizedTest
    @CsvSource({
        "GET, /api/admin/invites",
        "POST, /api/admin/invites",
        "DELETE, /api/admin/invites/ID",
        "POST, /api/admin/members/ID/new-password",
        "DELETE, /api/admin/members/ID",
        "GET, /api/admin/rota-que-ainda-nao-existe",
    })
    void adminRoutesRefuseEveryoneElse(String method, String route) throws Exception {
        UUID victim = insertMember("ana");
        insertMember("bia");
        Cookie bia = login("bia", PASSWORD).getCookie("session");
        String path = route.replace("ID", victim.toString());

        assertThat(send(request(HttpMethod.valueOf(method), path).param("name", "Eva").cookie(bia)).getStatus())
                .isEqualTo(403);
        assertThat(send(request(HttpMethod.valueOf(method), path).param("name", "Eva")).getStatus()).isEqualTo(401);
        assertThat(jdbc.sql("select count(*) from access_links").query(Integer.class).single()).isZero();
        assertThat(login("ana", PASSWORD).getStatus()).isEqualTo(204);
    }

    /** As permissões vêm do banco a cada pedido, então a mudança vale para quem já está conectado. */
    @Test
    void losingTheRoleTakesEffectAtOnce() throws Exception {
        jdbc.sql("update members set admin = false").update();

        assertThat(asAdmin(get("/api/admin/invites")).getStatus()).isEqualTo(403);
    }

    @Test
    void invitesAreListedWithTheirDeadline() throws Exception {
        invite("Eva");
        jdbc.sql("update access_links set expires_at = '2026-01-02T03:04:05Z'").update();
        invite("  Davi ");
        asAdmin(post("/api/admin/members/" + adminId + "/new-password"));

        MockHttpServletResponse invites = asAdmin(get("/api/admin/invites"));

        assertThat(JsonPath.<List<String>>read(invites.getContentAsString(), "$[*].name")).containsExactly("Davi", "Eva");
        assertThat(JsonPath.<Map<String, Object>>read(invites.getContentAsString(), "$[1]"))
                .containsOnlyKeys("id", "name", "expiresAt")
                .containsEntry("expiresAt", "2026-01-02T03:04:05Z");
    }

    @Test
    void inviteNeedsAName() throws Exception {
        for (String name : List.of("", "   ", "a".repeat(41))) {
            assertThat(asAdmin(post("/api/admin/invites").param("name", name)).getStatus()).isEqualTo(400);
        }
        assertThat(asAdmin(post("/api/admin/invites").param("name", "a".repeat(40))).getStatus()).isEqualTo(200);
    }

    @Test
    void newPasswordLinkBelongsToTheChosenMember() throws Exception {
        UUID bia = insertMember("bia");

        String token = read(asAdmin(post("/api/admin/members/" + bia + "/new-password")), "$.token");

        assertThat(check(token).getContentAsString()).isEqualTo("{\"name\":\"bia\",\"username\":\"bia\"}");
        assertThat(asAdmin(post("/api/admin/members/" + UUID.randomUUID() + "/new-password")).getStatus())
                .isEqualTo(404);
    }

    @Test
    void newLinksAreNeverStored() throws Exception {
        for (MockHttpServletResponse response : List.of(
                asAdmin(post("/api/admin/invites").param("name", "Eva")),
                asAdmin(post("/api/admin/members/" + adminId + "/new-password")))) {
            assertThat(response.getContentAsString()).contains("token");
            assertThat(response.getHeader("Cache-Control")).contains("no-store");
        }
    }

    @Test
    void removedMemberLosesAccess() throws Exception {
        UUID bia = insertMember("bia");
        Cookie session = login("bia", PASSWORD).getCookie("session");
        String link = read(asAdmin(post("/api/admin/members/" + bia + "/new-password")), "$.token");

        assertThat(remove(bia).getStatus()).isEqualTo(204);

        assertThat(me(session).getStatus()).isEqualTo(401);
        assertThat(login("bia", PASSWORD).getStatus()).isEqualTo(401);
        assertThat(check(link).getStatus()).isEqualTo(404);
        assertThat(asAdmin(post("/api/admin/members/" + bia + "/new-password")).getStatus()).isEqualTo(404);
        assertThat(jdbc.sql("select left_at is not null from members where id = :id").param("id", bia)
                .query(Boolean.class).single()).isTrue();
    }

    @Test
    void adminCannotRemoveTheOwnAccount() throws Exception {
        assertThat(remove(adminId).getStatus()).isEqualTo(409);

        assertThat(me(admin).getStatus()).isEqualTo(200);
    }

    @Test
    void cancelledInviteStopsWorking() throws Exception {
        String token = invite("Eva");
        String id = namesIn("/api/admin/invites", "id").getFirst();

        assertThat(asAdmin(delete("/api/admin/invites/" + id)).getStatus()).isEqualTo(204);

        assertThat(check(token).getStatus()).isEqualTo(404);
        assertThat(namesIn("/api/admin/invites", "id")).isEmpty();
    }

    private String invite(String name) throws Exception {
        return read(asAdmin(post("/api/admin/invites").param("name", name)), "$.token");
    }

    private MockHttpServletResponse remove(UUID member) throws Exception {
        return asAdmin(delete("/api/admin/members/" + member));
    }

    private MockHttpServletResponse check(String token) throws Exception {
        return send(post("/api/access-links/check").param("token", token));
    }

    private MockHttpServletResponse asAdmin(MockHttpServletRequestBuilder request) throws Exception {
        return send(request.cookie(admin));
    }

    private List<String> namesIn(String path, String field) throws Exception {
        return read(asAdmin(get(path)), "$[*]." + field);
    }

    private static <T> T read(MockHttpServletResponse response, String jsonPath) throws Exception {
        assertThat(response.getStatus()).isEqualTo(200);
        response.setCharacterEncoding("UTF-8");
        return JsonPath.read(response.getContentAsString(), jsonPath);
    }
}
