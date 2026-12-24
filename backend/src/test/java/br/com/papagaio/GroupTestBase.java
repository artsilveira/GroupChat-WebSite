package br.com.papagaio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import java.sql.Connection;
import java.sql.DriverManager;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Quatro pessoas conectadas e o que elas fazem no site. Arthur é o administrador. */
abstract class GroupTestBase extends IntegrationTest {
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

    /** As enquetes do Início: as abertas e depois as encerradas. */
    protected List<Map<String, Object>> list(Cookie viewer) throws Exception {
        List<Map<String, Object>> polls = new ArrayList<>(home(viewer, "$.open[*]"));
        polls.addAll(home(viewer, "$.news[*].poll[?(@.id)]"));
        return polls;
    }

    protected <T> List<T> home(Cookie viewer, String path) throws Exception {
        return JsonPath.read(textOf(viewer, "/api/home"), path);
    }

    protected <T> List<T> history(Cookie viewer, String path) throws Exception {
        return JsonPath.read(textOf(viewer, "/api/history"), path);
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

    /** Guarda uma frase. {@code fields} são pares de nome e valor, como "context" e o contexto. */
    protected String keepQuote(Cookie keeper, String text, String saidBy, String... fields) throws Exception {
        return idOf(sendQuote(keeper, text, memberId(saidBy), fields));
    }

    protected MockHttpServletResponse sendQuote(Cookie keeper, String text, String saidBy, String... fields)
            throws Exception {
        MockHttpServletRequestBuilder request = post("/api/quotes").param("text", text).param("saidBy", saidBy);
        for (int i = 0; i < fields.length; i += 2) {
            request.param(fields[i], fields[i + 1]);
        }
        return as(keeper, request);
    }

    protected MockHttpServletResponse react(Cookie member, String quote, String kind) throws Exception {
        return as(member, post("/api/quotes/" + quote + "/reaction").param("kind", kind));
    }

    protected Map<String, Object> readQuote(Cookie viewer, String quote) throws Exception {
        return JsonPath.read(textOf(viewer, "/api/quotes/" + quote), "$");
    }

    protected String memberId(String name) {
        return jdbc.sql("select id from members where display_name = :name").param("name", name)
                .query(UUID.class).single().toString();
    }

    /** A pessoa sai do grupo. */
    protected void leave(String name) {
        jdbc.sql("update members set left_at = now() where display_name = :name").param("name", name).update();
    }

    protected int count(String table) {
        return jdbc.sql("select count(*) from " + table).query(Integer.class).single();
    }

    /** Segura a enquete até as duas ações estarem esperando por ela, uma atrás da outra. */
    protected List<Integer> inOrder(String poll, Callable<MockHttpServletResponse> first,
            Callable<MockHttpServletResponse> second) throws Exception {
        try (Connection holder = DriverManager.getConnection(
                POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())) {
            holder.setAutoCommit(false);
            holder.createStatement().execute("select from polls where id = '" + poll + "' for update");
            CompletableFuture<Integer> firstStatus = inBackground(first);
            await().atMost(Duration.ofSeconds(10)).until(() -> waitingForLocks() == 1);
            CompletableFuture<Integer> secondStatus = inBackground(second);
            await().atMost(Duration.ofSeconds(10)).until(() -> waitingForLocks() == 2);
            holder.commit();
            return List.of(firstStatus.get(), secondStatus.get());
        }
    }

    protected static CompletableFuture<Integer> inBackground(Callable<MockHttpServletResponse> action) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return action.call().getStatus();
            } catch (Exception failure) {
                throw new CompletionException(failure);
            }
        });
    }

    protected MockHttpServletResponse as(Cookie member, MockHttpServletRequestBuilder request) throws Exception {
        return send(request.cookie(member));
    }

    private static String idOf(MockHttpServletResponse created) throws Exception {
        assertThat(created.getStatus()).isEqualTo(200);
        return JsonPath.read(created.getContentAsString(), "$.id");
    }
}
