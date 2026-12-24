package br.com.papagaio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Quatro pessoas conectadas e o que elas fazem com uma enquete. Arthur é o administrador. */
abstract class PollTestBase extends IntegrationTest {
    protected Cookie arthur;
    protected Cookie bia;
    protected Cookie caio;
    protected Cookie davi;

    @BeforeEach
    void loginEveryone() throws Exception {
        insertAdmin("Arthur");
        insertMember("Bia");
        insertMember("Caio");
        insertMember("Davi");
        arthur = login("arthur", PASSWORD).getCookie("session");
        bia = login("bia", PASSWORD).getCookie("session");
        caio = login("caio", PASSWORD).getCookie("session");
        davi = login("davi", PASSWORD).getCookie("session");
    }

    protected String createCommon(Cookie author, String question, String... options) throws Exception {
        return idOf(create(author, "COMMON", question, options));
    }

    protected String createWhoDeserves(Cookie author, String question) throws Exception {
        return idOf(create(author, "WHO_DESERVES", question));
    }

    protected MockHttpServletResponse create(Cookie author, String kind, String question, String... options)
            throws Exception {
        return as(author, withOptions(post("/api/polls").param("kind", kind).param("question", question), options));
    }

    protected static MockHttpServletRequestBuilder withOptions(
            MockHttpServletRequestBuilder request, String... options) {
        for (String option : options) {
            request.param("option", option);
        }
        return request;
    }

    protected MockHttpServletResponse vote(Cookie voter, String poll, String label) throws Exception {
        return voteFor(voter, poll, optionId(poll, label));
    }

    protected MockHttpServletResponse voteFor(Cookie voter, String poll, String option) throws Exception {
        return as(voter, post("/api/polls/" + poll + "/vote").param("option", option));
    }

    protected MockHttpServletResponse close(Cookie member, String poll) throws Exception {
        return as(member, post("/api/polls/" + poll + "/close"));
    }

    protected String optionId(String poll, String label) {
        return jdbc.sql("""
                select o.id from poll_options o left join members m on m.id = o.member_id
                where poll_id = :poll and coalesce(label, display_name) = :label""")
                .param("poll", UUID.fromString(poll)).param("label", label)
                .query(UUID.class).single().toString();
    }

    /** Como se a enquete tivesse encerrado há alguns dias. */
    protected void closedDaysAgo(String poll, int days) {
        jdbc.sql("update polls set closes_at = now() - make_interval(days => :days) where id = :poll")
                .param("days", days).param("poll", UUID.fromString(poll)).update();
    }

    protected Map<String, Object> read(Cookie viewer, String poll) throws Exception {
        return JsonPath.read(textOf(viewer, "/api/polls/" + poll), "$");
    }

    protected List<Map<String, Object>> list(Cookie viewer) throws Exception {
        return JsonPath.read(textOf(viewer, "/api/polls"), "$");
    }

    protected String textOf(Cookie viewer, String path) throws Exception {
        MockHttpServletResponse response = as(viewer, get(path));
        assertThat(response.getStatus()).isEqualTo(200);
        response.setCharacterEncoding("UTF-8");
        return response.getContentAsString();
    }

    /** Um campo de cada opção, na ordem em que elas chegam. */
    @SuppressWarnings("unchecked")
    protected static List<Object> ofOptions(Map<String, Object> poll, String field) {
        return ((List<Map<String, Object>>) poll.get("options")).stream().map(option -> option.get(field)).toList();
    }

    protected MockHttpServletResponse as(Cookie member, MockHttpServletRequestBuilder request) throws Exception {
        return send(request.cookie(member));
    }

    private static String idOf(MockHttpServletResponse created) throws Exception {
        assertThat(created.getStatus()).isEqualTo(200);
        return JsonPath.read(created.getContentAsString(), "$.id");
    }
}
