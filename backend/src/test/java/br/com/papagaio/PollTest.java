package br.com.papagaio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

import jakarta.servlet.http.Cookie;
import java.sql.Connection;
import java.sql.DriverManager;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockHttpServletResponse;

class PollTest extends PollTestBase {
    @ParameterizedTest
    @CsvSource({
        "GET, /api/polls",
        "GET, /api/polls/ID",
        "POST, /api/polls",
        "POST, /api/polls/ID/edit",
        "POST, /api/polls/ID/vote",
        "POST, /api/polls/ID/close",
        "DELETE, /api/polls/ID",
    })
    void everyRouteRequiresLogin(String method, String route) throws Exception {
        String poll = createCommon(davi, "Qual filme?", "Duna", "Ainda estou aqui");

        assertThat(send(request(HttpMethod.valueOf(method), route.replace("ID", poll))).getStatus()).isEqualTo(401);
    }

    @Test
    void newPollIsOpenForSevenDays() throws Exception {
        String poll = createCommon(davi, "  Qual filme na sexta? ", "Duna", "Ainda estou aqui");

        assertThat(read(davi, poll))
                .containsEntry("id", poll)
                .containsEntry("kind", "COMMON")
                .containsEntry("question", "Qual filme na sexta?")
                .containsEntry("author", "Davi")
                .containsEntry("mine", true)
                .containsEntry("open", true)
                .containsEntry("votes", 0)
                .containsEntry("myOption", null);
        assertThat(read(bia, poll)).containsEntry("mine", false);
        assertThat(Duration.between(Instant.now(), Instant.parse((String) read(bia, poll).get("closesAt"))))
                .isBetween(Duration.ofDays(7).minusMinutes(1), Duration.ofDays(7));
    }

    @Test
    void commonPollShowsVotesAndNames() throws Exception {
        String poll = createCommon(davi, "Qual filme?", "Duna", "Ainda estou aqui");
        vote(caio, poll, "Duna");
        vote(bia, poll, "Duna");
        vote(davi, poll, "Ainda estou aqui");

        Map<String, Object> whileOpen = read(arthur, poll);
        close(davi, poll);
        Map<String, Object> afterClosing = read(arthur, poll);

        assertThat(whileOpen).containsEntry("open", true);
        assertThat(afterClosing).containsEntry("open", false);
        for (Map<String, Object> seen : List.of(whileOpen, afterClosing)) {
            assertThat(seen).containsEntry("votes", 3);
            assertThat(ofOptions(seen, "votes")).containsExactly(2, 1);
            assertThat(ofOptions(seen, "voters")).containsExactly(List.of("Bia", "Caio"), List.of("Davi"));
        }
    }

    @Test
    void optionsKeepTheOrderTheyWereWritten() throws Exception {
        String poll = createCommon(davi, "Quando?", "sexta", " ", "  sábado, à noite ", "", "domingo", "hoje");

        assertThat(ofOptions(read(bia, poll), "label")).containsExactly("sexta", "sábado, à noite", "domingo", "hoje");
    }

    @Test
    void whoDeservesListsEveryoneInTheGroup() throws Exception {
        insertMember("Álvaro");
        leave(insertMember("Eva"));

        String poll = createWhoDeserves(davi, "Quem mais atrasa?");

        assertThat(ofOptions(read(bia, poll), "label")).containsExactly("Álvaro", "Arthur", "Bia", "Caio", "Davi");
    }

    @Test
    void whoDeservesIgnoresWrittenOptions() throws Exception {
        assertThat(create(davi, "WHO_DESERVES", "Quem mais atrasa?", "Eu não").getStatus()).isEqualTo(200);

        assertThat(ofOptions(list(bia).getFirst(), "label")).containsExactly("Arthur", "Bia", "Caio", "Davi");
    }

    static Stream<Arguments> invalidPolls() {
        List<String> two = List.of("Duna", "Matrix");
        return Stream.of(
                Arguments.of("COMMON", " ", two),
                Arguments.of("COMMON", "a".repeat(141), two),
                Arguments.of("WHO_DESERVES", "", List.of()),
                Arguments.of("COMMON", "Qual?", List.of("Duna", " ")),
                // O Spring separaria pelas vírgulas uma opção que chega sozinha.
                Arguments.of("COMMON", "Qual?", List.of("Duna, Matrix")),
                Arguments.of("COMMON", "Qual?", IntStream.rangeClosed(1, 11).mapToObj(i -> "Opção " + i).toList()),
                Arguments.of("COMMON", "Qual?", List.of("Duna", "a".repeat(81))),
                Arguments.of("COMMON", "Qual?", List.of("Duna", "Matrix", " duna")),
                Arguments.of("OUTRO", "Qual?", two));
    }

    @ParameterizedTest
    @MethodSource("invalidPolls")
    void invalidPollsAreRefused(String kind, String question, List<String> options) throws Exception {
        assertThat(create(davi, kind, question, options.toArray(String[]::new)).getStatus()).isEqualTo(400);

        assertThat(list(davi)).isEmpty();
    }

    @Test
    void longestTextsAreAccepted() throws Exception {
        String poll = createCommon(davi, "a".repeat(140), IntStream.range(0, 10)
                .mapToObj(i -> i + "b".repeat(79)).toArray(String[]::new));

        assertThat(ofOptions(read(bia, poll), "id")).hasSize(10);
    }

    @Test
    void votingAgainChangesTheVote() throws Exception {
        String poll = createCommon(davi, "Qual filme?", "Duna", "Matrix");
        assertThat(vote(bia, poll, "Duna").getStatus()).isEqualTo(204);
        assertThat(vote(bia, poll, "Matrix").getStatus()).isEqualTo(204);

        assertThat(read(bia, poll)).containsEntry("votes", 1).containsEntry("myOption", optionId(poll, "Matrix"));
        assertThat(ofOptions(read(bia, poll), "votes")).containsExactly(0, 1);
    }

    @Test
    void simultaneousVotesCountOnce() throws Exception {
        String poll = createCommon(davi, "Qual filme?", "Duna", "Matrix");
        String duna = optionId(poll, "Duna");

        List<CompletableFuture<Integer>> votes = IntStream.range(0, 20)
                .mapToObj(i -> inBackground(() -> voteFor(bia, poll, duna))).toList();

        assertThat(votes.stream().map(CompletableFuture::join)).containsOnly(204);
        assertThat(read(davi, poll)).containsEntry("votes", 1);
    }

    @Test
    void optionFromAnotherPollIsRefused() throws Exception {
        String films = createCommon(davi, "Qual filme?", "Duna", "Matrix");
        String days = createCommon(davi, "Quando?", "sexta", "sábado");

        assertThat(voteFor(bia, films, optionId(days, "sexta")).getStatus()).isEqualTo(400);
        assertThat(voteFor(bia, films, UUID.randomUUID().toString()).getStatus()).isEqualTo(400);
        assertThat(read(bia, films)).containsEntry("votes", 0);
        assertThat(read(bia, days)).containsEntry("votes", 0);
    }

    @Test
    void pollClosesAfterSevenDays() throws Exception {
        String poll = createCommon(davi, "Qual filme?", "Duna", "Matrix");
        vote(bia, poll, "Duna");
        closedDaysAgo(poll, 0);

        assertThat(vote(caio, poll, "Duna").getStatus()).isEqualTo(409);
        assertThat(vote(bia, poll, "Matrix").getStatus()).isEqualTo(409);
        assertThat(read(bia, poll)).containsEntry("open", false);
        assertThat(ofOptions(read(bia, poll), "votes")).containsExactly(1, 0);
    }

    @Test
    void onlyTheAuthorCloses() throws Exception {
        String poll = createCommon(davi, "Qual filme?", "Duna", "Matrix");

        assertThat(close(bia, poll).getStatus()).isEqualTo(403);
        assertThat(close(arthur, poll).getStatus()).isEqualTo(403);
        assertThat(read(bia, poll)).containsEntry("open", true);

        assertThat(close(davi, poll).getStatus()).isEqualTo(204);
        assertThat(read(bia, poll)).containsEntry("open", false);
    }

    @Test
    void closingTwiceKeepsTheFirstDate() throws Exception {
        String poll = createCommon(davi, "Qual filme?", "Duna", "Matrix");
        closedDaysAgo(poll, 3);
        Object closesAt = read(davi, poll).get("closesAt");

        assertThat(close(davi, poll).getStatus()).isEqualTo(204);

        assertThat(read(davi, poll)).containsEntry("closesAt", closesAt);
    }

    @Test
    void noVoteEntersAfterClosing() throws Exception {
        String poll = createCommon(davi, "Qual filme?", "Duna", "Matrix");
        String duna = optionId(poll, "Duna");

        assertThat(inOrder(poll, () -> close(davi, poll), () -> voteFor(bia, poll, duna))).containsExactly(204, 409);
        assertThat(read(bia, poll)).containsEntry("votes", 0);
    }

    @Test
    void editingWorksUntilTheFirstVote() throws Exception {
        String poll = createCommon(davi, "Qual filme?", "Duna", "Matrix");
        assertThat(edit(bia, poll, "Qual livro?", "Duna", "1984").getStatus()).isEqualTo(403);
        assertThat(edit(arthur, poll, "Qual livro?", "Duna", "1984").getStatus()).isEqualTo(403);
        assertThat(edit(davi, poll, "Qual livro?", "Duna").getStatus()).isEqualTo(400);

        assertThat(edit(davi, poll, "Qual livro?", "1984", "Duna", "Torto arado").getStatus()).isEqualTo(204);
        assertThat(read(bia, poll)).containsEntry("question", "Qual livro?");
        assertThat(ofOptions(read(bia, poll), "label")).containsExactly("1984", "Duna", "Torto arado");

        vote(bia, poll, "1984");
        Map<String, Object> voted = read(bia, poll);
        assertThat(edit(davi, poll, "Outra?", "a", "b").getStatus()).isEqualTo(409);
        assertThat(read(bia, poll)).isEqualTo(voted);
    }

    @Test
    void closedPollCannotBeEdited() throws Exception {
        String poll = createCommon(davi, "Qual filme?", "Duna", "Matrix");
        close(davi, poll);

        assertThat(edit(davi, poll, "Outra?", "a", "b").getStatus()).isEqualTo(409);
    }

    @Test
    void editingWhoDeservesChangesOnlyTheQuestion() throws Exception {
        String poll = createWhoDeserves(davi, "Quem mais atrasa?");
        Object people = read(davi, poll).get("options");

        assertThat(edit(davi, poll, "Quem sempre atrasa?", "a", "b").getStatus()).isEqualTo(204);

        assertThat(read(davi, poll)).containsEntry("question", "Quem sempre atrasa?").containsEntry("options", people);
    }

    @Test
    void editNeverLosesAVote() throws Exception {
        String poll = createCommon(davi, "Qual filme?", "Duna", "Matrix");
        String duna = optionId(poll, "Duna");

        assertThat(inOrder(poll, () -> edit(davi, poll, "Outra?", "a", "b"), () -> voteFor(bia, poll, duna)))
                .containsExactly(204, 400);
        String a = optionId(poll, "a");
        assertThat(inOrder(poll, () -> voteFor(bia, poll, a), () -> edit(davi, poll, "Mais outra?", "c", "d")))
                .containsExactly(204, 409);
        assertThat(read(bia, poll)).containsEntry("question", "Outra?").containsEntry("myOption", a);
    }

    @Test
    void authorAndAdministratorDelete() throws Exception {
        for (Cookie allowed : List.of(davi, arthur)) {
            String poll = createCommon(davi, "Qual filme?", "Duna", "Matrix");
            vote(bia, poll, "Duna");
            assertThat(as(bia, delete("/api/polls/" + poll)).getStatus()).isEqualTo(403);

            assertThat(as(allowed, delete("/api/polls/" + poll)).getStatus()).isEqualTo(204);

            assertThat(as(bia, get("/api/polls/" + poll)).getStatus()).isEqualTo(404);
            assertThat(count("polls") + count("poll_options") + count("votes")).isZero();
        }
    }

    @Test
    void unknownPollIsNotFound() throws Exception {
        String poll = UUID.randomUUID().toString();

        assertThat(Stream.of(as(davi, get("/api/polls/" + poll)), edit(davi, poll, "Qual?", "a", "b"),
                        voteFor(davi, poll, UUID.randomUUID().toString()), close(davi, poll),
                        as(davi, delete("/api/polls/" + poll)))
                .map(MockHttpServletResponse::getStatus)).containsOnly(404);
    }

    @Test
    void listShowsOpenAndRecentPolls() throws Exception {
        String recent = createCommon(davi, "Encerrada há 6 dias", "a", "b");
        String old = createCommon(davi, "Encerrada há 8 dias", "a", "b");
        String open = createWhoDeserves(bia, "Aberta");
        closedDaysAgo(recent, 6);
        closedDaysAgo(old, 8);
        vote(caio, open, "Bia");

        List<Map<String, Object>> polls = list(caio);

        // O mesmo formato da enquete sozinha, da mais nova para a mais antiga.
        assertThat(polls).containsExactly(read(caio, open), read(caio, recent));
    }

    @Test
    void oldClosedPollOpensOnlyByTheLink() throws Exception {
        String common = createCommon(davi, "Qual filme?", "Duna", "Matrix");
        String secret = createWhoDeserves(davi, "Quem mais atrasa?");
        for (Cookie voter : List.of(bia, caio, davi)) {
            vote(voter, common, "Matrix");
            vote(voter, secret, "Caio");
        }
        closedDaysAgo(common, 8);
        closedDaysAgo(secret, 8);

        assertThat(list(arthur)).isEmpty();
        Map<String, Object> commonResult = read(arthur, common);
        assertThat(commonResult).containsEntry("open", false);
        assertThat(ofOptions(commonResult, "votes")).containsExactly(0, 3);
        assertThat(ofOptions(commonResult, "voters")).containsExactly(List.of(), List.of("Bia", "Caio", "Davi"));
        Map<String, Object> secretResult = read(arthur, secret);
        assertThat(secretResult).containsEntry("open", false);
        assertThat(ofOptions(secretResult, "votes")).containsExactly(0, 0, 3, 0);
        assertThat(ofOptions(secretResult, "voters")).isEqualTo(Collections.nCopies(4, null));
    }

    @Test
    void whoLeavesStaysInThePoll() throws Exception {
        String common = createCommon(caio, "Qual filme?", "Duna", "Matrix");
        String secret = createWhoDeserves(davi, "Quem mais atrasa?");
        vote(caio, common, "Duna");

        leave(jdbc.sql("select id from members where username = 'Caio'").query(UUID.class).single());

        assertThat(read(bia, common)).containsEntry("author", "Caio");
        assertThat(ofOptions(read(bia, common), "voters")).containsExactly(List.of("Caio"), List.of());
        assertThat(ofOptions(read(bia, secret), "label")).contains("Caio");
        assertThat(vote(bia, secret, "Caio").getStatus()).isEqualTo(204);
    }

    private MockHttpServletResponse edit(Cookie member, String poll, String question, String... options)
            throws Exception {
        return as(member, withOptions(post("/api/polls/" + poll + "/edit").param("question", question), options));
    }

    private void leave(UUID member) {
        jdbc.sql("update members set left_at = now() where id = :id").param("id", member).update();
    }

    private int count(String table) {
        return jdbc.sql("select count(*) from " + table).query(Integer.class).single();
    }

    /** Segura a enquete até as duas ações estarem esperando por ela, uma atrás da outra. */
    private List<Integer> inOrder(String poll, Callable<MockHttpServletResponse> first,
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

    private static CompletableFuture<Integer> inBackground(Callable<MockHttpServletResponse> action) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return action.call().getStatus();
            } catch (Exception failure) {
                throw new CompletionException(failure);
            }
        });
    }
}
