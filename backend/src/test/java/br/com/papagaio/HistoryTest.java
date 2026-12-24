package br.com.papagaio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

import jakarta.servlet.http.Cookie;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockHttpServletResponse;

class HistoryTest extends GroupTestBase {
    private static final String QUOTES = "$[*].quote.text";
    private static final String POLLS = "$[*].poll.question";

    @ParameterizedTest
    @CsvSource({
        "GET, /api/history",
        "GET, /api/home",
        "POST, /api/polls/ID/keep",
        "DELETE, /api/polls/ID/keep",
    })
    void everyRouteRequiresLogin(String method, String route) throws Exception {
        String poll = votedAndClosed("Qual filme?");

        assertThat(send(request(HttpMethod.valueOf(method), route.replace("ID", poll))).getStatus()).isEqualTo(401);
    }

    @Test
    void eachKindEntersByItsRule() throws Exception {
        keepQuote(davi, "guardada", "Caio");
        ask("pergunta aberta");
        close(davi, ask("pergunta encerrada"));
        whoDeserves("com três votos", 3);
        whoDeserves("com dois votos", 2);
        votedAndClosed("comum");
        keep(bia, votedAndClosed("comum guardada"));

        assertThat(history(arthur, QUOTES)).containsExactlyInAnyOrder("guardada", "pergunta encerrada");
        assertThat(history(arthur, POLLS)).containsExactlyInAnyOrder("com três votos", "comum guardada");
    }

    @Test
    void openWhoDeservesWaitsForTheEnd() throws Exception {
        String poll = createWhoDeserves(davi, "Quem mais atrasa?");
        for (Cookie voter : List.of(bia, caio, davi)) {
            vote(voter, poll, "Bia");
        }
        assertThat(history(arthur, "$")).isEmpty();

        close(davi, poll);

        assertThat(history(arthur, POLLS)).containsExactly("Quem mais atrasa?");
    }

    @Test
    void orderedByWhenItHappened() throws Exception {
        keepQuote(davi, "só 2024", "Caio", "year", "2024");
        keepQuote(davi, "31/12/2023", "Caio", "day", "2023-12-31");
        keepQuote(davi, "09/03/2024", "Caio", "day", "2024-03-09");
        keepQuote(davi, "só 2023", "Caio", "year", "2023");
        String poll = votedAndClosed("Qual filme?");
        keep(bia, poll);
        // Ainda é 5 de janeiro em São Paulo.
        jdbc.sql("update polls set closes_at = '2024-01-06T02:00:00Z'").update();
        keepQuote(davi, "06/01/2024", "Caio", "day", "2024-01-06");
        keepQuote(davi, "hoje", "Caio");

        assertThat(textsOf(history(arthur, "$")))
                .containsExactly("hoje", "09/03/2024", "06/01/2024", "Qual filme?", "só 2024", "31/12/2023", "só 2023");
        assertThat(history(arthur, "$[?(@.poll != null)].date")).containsExactly("2024-01-05");
    }

    @Test
    void keepingACommonPoll() throws Exception {
        String poll = votedAndClosed("Qual filme?");
        assertThat(read(arthur, poll)).containsEntry("keptBy", null).containsEntry("canUnkeep", false);

        assertThat(keep(bia, poll).getStatus()).isEqualTo(204);
        assertThat(keep(caio, poll).getStatus()).isEqualTo(204);

        assertThat(read(arthur, poll)).containsEntry("keptBy", "Bia").containsEntry("canUnkeep", false);
        assertThat(read(bia, poll)).containsEntry("canUnkeep", true);
        assertThat(read(davi, poll)).containsEntry("canUnkeep", true);
    }

    @Test
    void onlyFinishedCommonPollsAreKept() throws Exception {
        String open = createCommon(davi, "Aberta", "Duna", "Matrix");
        vote(bia, open, "Duna");
        String withoutVotes = createCommon(davi, "Sem votos", "Duna", "Matrix");
        close(davi, withoutVotes);
        String question = ask("pergunta");
        close(davi, question);

        assertThat(keep(bia, open).getStatus()).isEqualTo(409);
        assertThat(keep(bia, withoutVotes).getStatus()).isEqualTo(409);
        assertThat(keep(bia, whoDeserves("secreta", 3)).getStatus()).isEqualTo(400);
        assertThat(keep(bia, question).getStatus()).isEqualTo(400);
        assertThat(keep(bia, UUID.randomUUID().toString()).getStatus()).isEqualTo(404);
        assertThat(count("polls where kept_by is not null or kept_at is not null")).isZero();
    }

    @Test
    void simultaneousKeepsHaveOneOwner() throws Exception {
        String poll = votedAndClosed("Qual filme?");

        assertThat(inOrder(poll, () -> keep(bia, poll), () -> keep(caio, poll))).containsExactly(204, 204);

        assertThat(read(arthur, poll)).containsEntry("keptBy", "Bia");
    }

    @Test
    void whoKeptAndTheAuthorUndo() throws Exception {
        String poll = votedAndClosed("Qual filme?");
        for (Cookie allowed : List.of(bia, davi)) {
            keep(bia, poll);
            assertThat(undoKeep(caio, poll).getStatus()).isEqualTo(403);
            assertThat(undoKeep(arthur, poll).getStatus()).isEqualTo(403);

            assertThat(undoKeep(allowed, poll).getStatus()).isEqualTo(204);
            assertThat(undoKeep(allowed, poll).getStatus()).isEqualTo(204);

            assertThat(history(arthur, "$")).isEmpty();
            assertThat(read(arthur, poll)).containsEntry("keptBy", null).containsEntry("votes", 1);
        }
    }

    @Test
    void quoteWaitsInWithYouUntilOpened() throws Exception {
        String quote = keepQuote(davi, "guardada", "Caio");
        jdbc.sql("update quotes set created_at = now() - interval '8 days'").update();
        assertThat(home(caio, "$.withYou[*].id")).containsExactly(quote);
        assertThat(home(caio, "$.news")).isEmpty();
        assertThat(home(davi, "$.withYou")).isEmpty();
        assertThat(readQuote(caio, quote)).containsEntry("withYou", true);
        assertThat(readQuote(bia, quote)).containsEntry("withYou", false);

        assertThat(seen(bia, quote).getStatus()).isEqualTo(204);
        assertThat(home(caio, "$.withYou")).hasSize(1);

        jdbc.sql("update quotes set created_at = now()").update();
        assertThat(seen(caio, quote).getStatus()).isEqualTo(204);
        assertThat(home(caio, "$.withYou")).isEmpty();
        assertThat(home(caio, "$.news[*].quote.id")).containsExactly(quote);
    }

    @Test
    void revealedQuestionIsAnnouncedToWhoSaidIt() throws Exception {
        String poll = ask("pergunta");
        close(davi, poll);

        assertThat(home(caio, "$.withYou[*].text")).containsExactly("pergunta");
        assertThat(home(caio, "$.news")).isEmpty();
        assertThat(home(bia, "$.news[*].quote.text")).containsExactly("pergunta");
    }

    @Test
    void ownQuoteIsNotAnnounced() throws Exception {
        keepQuote(caio, "minha", "Caio");

        assertThat(home(caio, "$.withYou")).isEmpty();
        assertThat(home(caio, "$.news[*].quote.text")).containsExactly("minha");
    }

    @Test
    void nothingAppearsTwice() throws Exception {
        String quote = keepQuote(davi, "guardada", "Caio");
        String openQuestion = ask("pergunta aberta");
        String revealed = ask("pergunta encerrada");
        close(davi, revealed);
        String open = createCommon(davi, "aberta", "Duna", "Matrix");
        String kept = votedAndClosed("guardada");
        keep(bia, kept);

        assertThat(home(caio, "$.withYou[*].id")).hasSize(2).contains(quote);
        assertThat(home(caio, "$.open[*].id")).containsExactly(open, openQuestion);
        assertThat(home(caio, "$.news[*].poll.id")).containsExactly(kept);
        assertThat(home(caio, "$.news")).hasSize(1);
        assertThat(home(bia, "$.news")).hasSize(3);
    }

    /** O que conta é quando foi guardado, revelado ou encerrado, e não quando a frase foi dita. */
    @Test
    void newsLastsSevenDays() throws Exception {
        keepQuote(davi, "frase velha", "Caio");
        jdbc.sql("update quotes set created_at = now() - interval '8 days'").update();
        closedDaysAgo(ask("revelada há 8 dias"), 8);
        String asked = ask("revelada há 6 dias");
        jdbc.sql("update quotes set created_at = now() - interval '13 days' where text = 'revelada há 6 dias'").update();
        closedDaysAgo(asked, 6);
        keepQuote(davi, "de 2019, guardada hoje", "Caio", "year", "2019");
        String old = votedAndClosed("encerrada há 30 dias");
        closedDaysAgo(old, 30);
        closedDaysAgo(votedAndClosed("encerrada há 6 dias"), 6);

        assertThat(home(bia, "$.news[*].quote.text")).containsExactly("de 2019, guardada hoje", "revelada há 6 dias");
        assertThat(home(bia, "$.news[*].poll.question")).containsExactly("encerrada há 6 dias");

        keep(arthur, old);

        assertThat(home(bia, "$.news[*].poll.question"))
                .containsExactly("encerrada há 30 dias", "encerrada há 6 dias");
    }

    /** O texto de cada item, seja frase ou enquete. */
    private static List<Object> textsOf(List<Map<String, Map<String, Object>>> items) {
        return items.stream()
                .map(item -> item.get("quote") != null ? item.get("quote").get("text") : item.get("poll").get("question"))
                .toList();
    }

    private String ask(String text) throws Exception {
        return keepQuote(davi, text, "Caio", "other", memberId("Bia"), "other", memberId("Arthur"));
    }

    private String votedAndClosed(String question) throws Exception {
        String poll = createCommon(davi, question, "Duna", "Matrix");
        vote(caio, poll, "Duna");
        close(davi, poll);
        return poll;
    }

    private String whoDeserves(String question, int votes) throws Exception {
        String poll = createWhoDeserves(davi, question);
        for (Cookie voter : Stream.of(bia, caio, davi).limit(votes).toList()) {
            vote(voter, poll, "Bia");
        }
        close(davi, poll);
        return poll;
    }

    private MockHttpServletResponse keep(Cookie member, String poll) throws Exception {
        return as(member, post("/api/polls/" + poll + "/keep"));
    }

    private MockHttpServletResponse undoKeep(Cookie member, String poll) throws Exception {
        return as(member, delete("/api/polls/" + poll + "/keep"));
    }

    private MockHttpServletResponse seen(Cookie member, String quote) throws Exception {
        return as(member, post("/api/quotes/" + quote + "/seen"));
    }
}
