package br.com.papagaio;

import static java.util.Arrays.asList;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import jakarta.servlet.http.Cookie;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** "Quem disse isso?" não entrega a resposta antes da hora. Davi pergunta sobre uma frase do Caio. */
class WhoSaidTest extends GroupTestBase {
    private static final String LATE = "Eu não tô atrasado, vocês é que chegaram cedo";

    @Test
    void openQuestionShowsTheQuoteAndThreePeople() throws Exception {
        insertMember("Eva");
        String poll = ask("Caio", "Eva", "Arthur");
        vote(bia, poll, "Eva");

        assertThat(read(bia, poll))
                .containsEntry("kind", "WHO_SAID")
                .containsEntry("question", "Quem disse isso?")
                .containsEntry("quote", LATE)
                .containsEntry("quoteId", null)
                .containsEntry("author", "Davi")
                .containsEntry("open", true)
                .containsEntry("votes", 1)
                .containsEntry("myOption", optionId(poll, "Eva"));
        assertThat(ofOptions(read(bia, poll), "label")).containsExactly("Arthur", "Caio", "Eva");
        assertThat(ofOptions(read(bia, poll), "votes")).isEqualTo(Collections.nCopies(3, null));
        assertThat(ofOptions(read(bia, poll), "voters")).isEqualTo(Collections.nCopies(3, null));
    }

    @Test
    void invalidQuestionsAreRefused() throws Exception {
        insertMember("Eva");
        String formerMember = memberId("Eva");
        leave("Eva");
        String[] ids = {memberId("Arthur"), memberId("Bia"), memberId("Davi")};

        assertThat(asList(
                askWith(ids[0]).getStatus(),
                askWith(ids).getStatus(),
                askWith(ids[0], ids[0]).getStatus(),
                askWith(ids[0], memberId("Caio")).getStatus(),
                askWith(ids[0], formerMember).getStatus(),
                askWith(ids[0], UUID.randomUUID().toString()).getStatus(),
                // Sem a frase, não há o que perguntar.
                create(davi, "WHO_SAID", "Quem disse isso?").getStatus())).containsOnly(400);
        assertThat(count("quotes") + count("polls")).isZero();
    }

    /** Compara o texto inteiro: se algo mudasse junto com a resposta, daria para descobrir. */
    @Test
    void openQuestionLooksTheSameWhateverTheAnswer() throws Exception {
        String poll = ask("Caio", "Bia", "Arthur");
        vote(bia, poll, "Arthur");
        vote(caio, poll, "Bia");
        vote(davi, poll, "Arthur");
        List<String> withCaio = everythingSeen(poll);

        for (String other : List.of("Bia", "Arthur", "Davi")) {
            jdbc.sql("update quotes set said_by = :other::uuid").param("other", memberId(other)).update();

            assertThat(everythingSeen(poll)).isEqualTo(withCaio);
        }
    }

    @Test
    void openQuestionHidesContextAndDate() throws Exception {
        String poll = ask("Caio", "Bia", "Arthur", "context", "No aniversário dele", "day", "2019-03-09");

        assertThat(String.join("", everythingSeen(poll))).doesNotContain("aniversário", "2019");
    }

    @Test
    void openQuestionIsNowhereElse() throws Exception {
        ask("Caio", "Bia", "Arthur");

        for (Cookie viewer : List.of(arthur, bia, caio, davi)) {
            assertThat(as(viewer, get("/api/quotes/" + hiddenQuote())).getStatus()).isEqualTo(404);
            assertThat(home(viewer, "$.withYou")).isEmpty();
            assertThat(home(viewer, "$.news")).isEmpty();
            assertThat(history(viewer, "$")).isEmpty();
        }
    }

    @Test
    void whoSaidItGetsTheSameAnswersAsAnyone() throws Exception {
        String poll = ask("Caio", "Bia", "Arthur");

        assertThat(everythingTried(caio, poll)).isEqualTo(everythingTried(bia, poll));
        assertThat(count("quotes")).isEqualTo(1);
        assertThat(count("reactions")).isZero();
        assertThat(jdbc.sql("select seen from quotes").query(Boolean.class).single()).isFalse();
        assertThat(read(bia, poll)).containsEntry("open", true);
    }

    @Test
    void closingReveals() throws Exception {
        insertMember("Eva");
        Cookie eva = login("eva", PASSWORD).getCookie("session");
        String closed = ask("Caio", "Bia", "Eva", "context", "No portão", "year", "2024");
        String expired = ask("Caio", "Bia", "Eva", "context", "No portão", "year", "2024");
        for (String poll : List.of(closed, expired)) {
            vote(arthur, poll, "Caio");
            vote(bia, poll, "Eva");
            vote(eva, poll, "Caio");
        }
        close(davi, closed);
        closedDaysAgo(expired, 0);

        for (String poll : List.of(closed, expired)) {
            Map<String, Object> seen = read(bia, poll);
            // O resultado vem só da frase. A enquete continua sem mostrar nada.
            assertThat(seen).containsEntry("open", false);
            assertThat(ofOptions(seen, "votes")).isEqualTo(Collections.nCopies(3, null));
            assertThat(ofOptions(seen, "voters")).isEqualTo(Collections.nCopies(3, null));

            Map<String, Object> quote = readQuote(bia, (String) seen.get("quoteId"));
            assertThat(quote)
                    .containsEntry("text", LATE)
                    .containsEntry("saidBy", "Caio")
                    .containsEntry("keptBy", "Davi")
                    .containsEntry("keptAt", seen.get("closesAt"))
                    .containsEntry("context", "No portão")
                    .containsEntry("yearOnly", true)
                    .containsEntry("result", Map.of(
                            "right", 2,
                            "total", 3,
                            "options", List.of(
                                    Map.of("label", "Bia", "answer", false, "voters", List.of()),
                                    Map.of("label", "Caio", "answer", true, "voters", List.of("Arthur", "Eva")),
                                    Map.of("label", "Eva", "answer", false, "voters", List.of("Bia"))),
                            "apart", List.of()));
        }
    }

    @Test
    void authorAndWhoSaidItVoteApart() throws Exception {
        String poll = ask("Caio", "Bia", "Arthur");
        vote(bia, poll, "Caio");
        vote(caio, poll, "Bia");
        vote(davi, poll, "Caio");
        assertThat(read(arthur, poll)).containsEntry("votes", 3);

        assertThat(resultOf(poll)).isEqualTo(Map.of(
                "right", 1,
                "total", 1,
                "options", List.of(
                        Map.of("label", "Arthur", "answer", false, "voters", List.of()),
                        Map.of("label", "Bia", "answer", false, "voters", List.of()),
                        Map.of("label", "Caio", "answer", true, "voters", List.of("Bia"))),
                "apart", List.of(
                        Map.of("person", "Caio", "asked", false, "said", true, "vote", "Bia"),
                        Map.of("person", "Davi", "asked", true, "said", false, "vote", "Caio"))));
    }

    @Test
    void whoAskedCanBeWhoSaidIt() throws Exception {
        String poll = ask("Davi", "Bia", "Arthur");
        vote(davi, poll, "Bia");

        assertThat(resultOf(poll))
                .containsEntry("total", 0)
                .containsEntry("apart", List.of(Map.of("person", "Davi", "asked", true, "said", true, "vote", "Bia")));
    }

    @Test
    void withoutVotesTheQuoteIsStillRevealed() throws Exception {
        String poll = ask("Caio", "Bia", "Arthur");

        assertThat(resultOf(poll)).containsEntry("right", 0).containsEntry("total", 0).containsEntry("apart", List.of());
    }

    @Test
    void keptQuoteHasNoResult() throws Exception {
        assertThat(readQuote(bia, keepQuote(davi, LATE, "Caio"))).containsEntry("result", null);
    }

    @Test
    void noVoteEntersAfterRevealing() throws Exception {
        String poll = ask("Caio", "Bia", "Arthur");
        String option = optionId(poll, "Caio");

        assertThat(inOrder(poll, () -> close(davi, poll), () -> voteFor(bia, poll, option))).containsExactly(204, 409);
        assertThat(resultOf(poll)).containsEntry("total", 0);
    }

    @Test
    void questionCannotBeEdited() throws Exception {
        String poll = ask("Caio", "Bia", "Arthur");
        Map<String, Object> before = read(davi, poll);

        assertThat(as(davi, withOptions(post("/api/polls/" + poll + "/edit").param("question", "Outra?"), "a", "b"))
                .getStatus()).isEqualTo(400);

        assertThat(read(davi, poll)).isEqualTo(before);
    }

    @Test
    void deletingAnOpenQuestionDeletesTheQuote() throws Exception {
        for (Cookie allowed : List.of(davi, arthur)) {
            String poll = ask("Caio", "Bia", "Arthur");
            vote(bia, poll, "Caio");
            assertThat(removePoll(bia, poll).getStatus()).isEqualTo(403);

            assertThat(removePoll(allowed, poll).getStatus()).isEqualTo(204);

            assertNothingIsLeft();
        }
    }

    @Test
    void deletingTheQuoteDeletesTheQuestion() throws Exception {
        String poll = ask("Caio", "Bia", "Arthur");
        vote(bia, poll, "Caio");
        close(davi, poll);
        String quote = (String) read(caio, poll).get("quoteId");

        assertThat(removeQuote(caio, quote).getStatus()).isEqualTo(204);

        assertNothingIsLeft();
        assertThat(as(bia, get("/api/polls/" + poll)).getStatus()).isEqualTo(404);
    }

    /** Quem disse apaga a frase, e quem perguntou apaga a enquete. Um não pode travar o outro. */
    @Test
    void deletingBothAtTheSameTimeWorks() throws Exception {
        String first = ask("Caio", "Bia", "Arthur");
        close(davi, first);
        String firstQuote = (String) read(caio, first).get("quoteId");
        assertThat(inOrder(first, () -> removeQuote(caio, firstQuote), () -> removePoll(davi, first)))
                .containsExactly(204, 404);

        String second = ask("Caio", "Bia", "Arthur");
        close(davi, second);
        String secondQuote = (String) read(caio, second).get("quoteId");
        assertThat(inOrder(second, () -> removePoll(davi, second), () -> removeQuote(caio, secondQuote)))
                .containsExactly(204, 404);
        assertNothingIsLeft();
    }

    @Test
    void whoLeavesStaysInTheQuestion() throws Exception {
        String poll = ask("Caio", "Bia", "Arthur");
        vote(bia, poll, "Caio");
        leave("Caio");
        leave("Bia");

        assertThat(ofOptions(read(arthur, poll), "label")).containsExactly("Arthur", "Bia", "Caio");
        assertThat(resultOf(poll)).containsEntry("right", 1).containsEntry("total", 1);
    }

    private String ask(String saidBy, String other, String another, String... fields) throws Exception {
        List<String> all = new ArrayList<>(List.of("other", memberId(other), "other", memberId(another)));
        all.addAll(List.of(fields));
        return keepQuote(davi, LATE, saidBy, all.toArray(String[]::new));
    }

    private MockHttpServletResponse askWith(String... others) throws Exception {
        List<String> fields = new ArrayList<>();
        for (String other : others) {
            fields.addAll(List.of("other", other));
        }
        return sendQuote(davi, LATE, memberId("Caio"), fields.toArray(String[]::new));
    }

    /** O que cada pessoa recebe do site com a pergunta aberta. */
    private List<String> everythingSeen(String poll) throws Exception {
        List<String> seen = new ArrayList<>();
        for (Cookie viewer : List.of(arthur, bia, caio, davi)) {
            seen.add(textOf(viewer, "/api/polls/" + poll));
            seen.add(textOf(viewer, "/api/home"));
            seen.add(textOf(viewer, "/api/history"));
        }
        return seen;
    }

    /** As respostas a tudo o que alguém poderia tentar para descobrir, mesmo sabendo o código da frase. */
    private List<String> everythingTried(Cookie member, String poll) throws Exception {
        String quote = "/api/quotes/" + hiddenQuote();
        List<String> answers = new ArrayList<>();
        for (MockHttpServletRequestBuilder attempt : List.of(
                delete("/api/polls/" + poll), post("/api/polls/" + poll + "/close"), get(quote), delete(quote),
                post(quote + "/seen"), delete(quote + "/reaction"),
                post(quote + "/reaction").param("kind", "HAHA"))) {
            MockHttpServletResponse response = as(member, attempt);
            answers.add(response.getStatus() + " " + response.getErrorMessage() + response.getContentAsString());
        }
        return answers;
    }

    private String hiddenQuote() {
        return jdbc.sql("select id from quotes").query(UUID.class).single().toString();
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> resultOf(String poll) throws Exception {
        close(davi, poll);
        return (Map<String, Object>) readQuote(arthur, (String) read(arthur, poll).get("quoteId")).get("result");
    }

    private MockHttpServletResponse removePoll(Cookie member, String poll) throws Exception {
        return as(member, delete("/api/polls/" + poll));
    }

    private MockHttpServletResponse removeQuote(Cookie member, String quote) throws Exception {
        return as(member, delete("/api/quotes/" + quote));
    }

    private void assertNothingIsLeft() {
        assertThat(count("quotes") + count("polls") + count("poll_options") + count("votes")).isZero();
    }
}
