package br.com.papagaio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

import jakarta.servlet.http.Cookie;
import java.sql.Connection;
import java.sql.DriverManager;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockHttpServletResponse;

class QuoteTest extends GroupTestBase {
    private static final String LATE = "Eu não tô atrasado,\nvocês é que chegaram cedo";

    @ParameterizedTest
    @CsvSource({
        "POST, /api/quotes",
        "GET, /api/quotes/ID",
        "POST, /api/quotes/ID/seen",
        "POST, /api/quotes/ID/reaction",
        "DELETE, /api/quotes/ID/reaction",
        "DELETE, /api/quotes/ID",
    })
    void everyRouteRequiresLogin(String method, String route) throws Exception {
        String quote = keepQuote(davi, LATE, "Caio");

        assertThat(send(request(HttpMethod.valueOf(method), route.replace("ID", quote))).getStatus()).isEqualTo(401);
    }

    @Test
    void keptQuoteShowsWhoSaidIt() throws Exception {
        String quote = keepQuote(davi, "  " + LATE + " ", "Caio", "context", " No portão. ", "day", "2024-03-09");

        for (Cookie viewer : List.of(arthur, bia, caio, davi)) {
            assertThat(readQuote(viewer, quote))
                    .containsEntry("id", quote)
                    .containsEntry("text", LATE)
                    .containsEntry("saidBy", "Caio")
                    .containsEntry("keptBy", "Davi")
                    .containsEntry("context", "No portão.")
                    .containsEntry("date", "2024-03-09")
                    .containsEntry("yearOnly", false)
                    .containsEntry("reactions", List.of())
                    .containsEntry("myReaction", null);
        }
        assertThat(readQuote(davi, quote)).containsEntry("mine", true);
        assertThat(readQuote(caio, quote)).containsEntry("mine", false);
        assertThat(Instant.parse((String) readQuote(bia, quote).get("keptAt")))
                .isBetween(Instant.now().minusSeconds(60), Instant.now());
    }

    @Test
    void yearAloneIsEnough() throws Exception {
        String quote = keepQuote(davi, LATE, "Caio", "context", " ", "year", "2024");

        assertThat((String) readQuote(bia, quote).get("date")).startsWith("2024-");
        assertThat(readQuote(bia, quote)).containsEntry("yearOnly", true).containsEntry("context", null);
    }

    @Test
    void withoutADateItIsToday() throws Exception {
        LocalDate before = GroupTime.dayOf(Instant.now());

        String quote = keepQuote(davi, LATE, "Caio");

        assertThat(LocalDate.parse((String) readQuote(bia, quote).get("date")))
                .isBetween(before, GroupTime.dayOf(Instant.now()));
        assertThat(readQuote(bia, quote)).containsEntry("yearOnly", false);
    }

    /** O servidor roda em UTC, onde o dia vira três horas antes. */
    @Test
    void theDayIsTheOneInSaoPaulo() {
        assertThat(GroupTime.dayOf(Instant.parse("2027-01-01T02:59:59Z"))).isEqualTo("2026-12-31");
        assertThat(GroupTime.dayOf(Instant.parse("2027-01-01T03:00:00Z"))).isEqualTo("2027-01-01");
    }

    @Test
    void anyoneCanKeepTheirOwnQuote() throws Exception {
        assertThat(readQuote(bia, keepQuote(caio, LATE, "Caio")))
                .containsEntry("saidBy", "Caio").containsEntry("keptBy", "Caio");
    }

    static Stream<Arguments> invalidQuotes() {
        LocalDate tomorrow = GroupTime.dayOf(Instant.now()).plusDays(1);
        return Stream.of(
                Arguments.of(" \n ", new String[] {}),
                Arguments.of("a".repeat(301), new String[] {}),
                Arguments.of(LATE, new String[] {"context", "a".repeat(201)}),
                Arguments.of(LATE, new String[] {"day", tomorrow.toString()}),
                Arguments.of(LATE, new String[] {"day", "1899-12-31"}),
                Arguments.of(LATE, new String[] {"day", "ontem"}),
                Arguments.of(LATE, new String[] {"year", String.valueOf(tomorrow.getYear() + 1)}),
                Arguments.of(LATE, new String[] {"year", "24"}),
                Arguments.of(LATE, new String[] {"day", "2024-03-09", "year", "2024"}));
    }

    @ParameterizedTest
    @MethodSource("invalidQuotes")
    void invalidQuotesAreRefused(String text, String[] fields) throws Exception {
        assertThat(sendQuote(davi, text, memberId("Caio"), fields).getStatus()).isEqualTo(400);

        assertThat(count("quotes")).isZero();
    }

    @Test
    void onlyWhoIsInTheGroupIsQuoted() throws Exception {
        String formerMember = memberId("Caio");
        leave("Caio");

        assertThat(sendQuote(davi, LATE, formerMember).getStatus()).isEqualTo(400);
        assertThat(sendQuote(davi, LATE, UUID.randomUUID().toString()).getStatus()).isEqualTo(400);
        assertThat(count("quotes")).isZero();
    }

    @Test
    void longestTextsAreAccepted() throws Exception {
        String quote = keepQuote(davi, "a".repeat(300), "Caio", "context", "b".repeat(200), "day", "1900-01-01");

        assertThat(readQuote(bia, quote)).containsEntry("date", "1900-01-01");
    }

    @Test
    void reactionsShowWhoReacted() throws Exception {
        String quote = keepQuote(davi, LATE, "Caio");
        react(davi, quote, "HAHA");
        react(bia, quote, "HAHA");
        react(caio, quote, "ANGRY");
        react(arthur, quote, "LIKE");

        assertThat(readQuote(bia, quote))
                .containsEntry("myReaction", "HAHA")
                .containsEntry("reactions", List.of(
                        Map.of("kind", "LIKE", "people", List.of("Arthur")),
                        Map.of("kind", "HAHA", "people", List.of("Bia", "Davi")),
                        Map.of("kind", "ANGRY", "people", List.of("Caio"))));
    }

    @Test
    void eachPersonHasOneReaction() throws Exception {
        String quote = keepQuote(davi, LATE, "Caio");

        assertThat(react(bia, quote, "HAHA").getStatus()).isEqualTo(204);
        assertThat(react(bia, quote, "HAHA").getStatus()).isEqualTo(204);
        assertThat(readQuote(bia, quote).get("reactions"))
                .isEqualTo(List.of(Map.of("kind", "HAHA", "people", List.of("Bia"))));

        assertThat(react(bia, quote, "WOW").getStatus()).isEqualTo(204);
        assertThat(readQuote(bia, quote).get("reactions"))
                .isEqualTo(List.of(Map.of("kind", "WOW", "people", List.of("Bia"))));

        assertThat(unreact(bia, quote).getStatus()).isEqualTo(204);
        assertThat(unreact(bia, quote).getStatus()).isEqualTo(204);
        assertThat(readQuote(bia, quote)).containsEntry("reactions", List.of()).containsEntry("myReaction", null);
    }

    @Test
    void simultaneousReactionsCountOnce() throws Exception {
        String quote = keepQuote(davi, LATE, "Caio");

        List<CompletableFuture<Integer>> reactions = IntStream.range(0, 20)
                .mapToObj(i -> inBackground(() -> react(bia, quote, "HAHA"))).toList();

        assertThat(reactions.stream().map(CompletableFuture::join)).containsOnly(204);
        assertThat(count("reactions")).isEqualTo(1);
    }

    @Test
    void unknownReactionIsRefused() throws Exception {
        String quote = keepQuote(davi, LATE, "Caio");

        assertThat(react(bia, quote, "BANANA").getStatus()).isEqualTo(400);
        assertThat(count("reactions")).isZero();
    }

    @Test
    void whoSaidWhoKeptAndAdministratorDelete() throws Exception {
        for (Cookie allowed : List.of(caio, davi, arthur)) {
            String quote = keepQuote(davi, LATE, "Caio");
            react(bia, quote, "HAHA");
            assertThat(readQuote(bia, quote)).containsEntry("canDelete", false);
            assertThat(remove(bia, quote).getStatus()).isEqualTo(403);

            assertThat(readQuote(allowed, quote)).containsEntry("canDelete", true);
            assertThat(remove(allowed, quote).getStatus()).isEqualTo(204);

            assertThat(as(bia, get("/api/quotes/" + quote)).getStatus()).isEqualTo(404);
            assertThat(count("quotes") + count("reactions")).isZero();
        }
    }

    @Test
    void unknownQuoteIsNotFound() throws Exception {
        String quote = keepQuote(davi, LATE, "Caio");
        remove(davi, quote);

        assertThat(Stream.of(as(bia, get("/api/quotes/" + quote)), react(bia, quote, "HAHA"), remove(davi, quote))
                .map(MockHttpServletResponse::getStatus)).containsOnly(404);
    }

    /** Segura a frase apagada, sem terminar, até a reação estar esperando por ela. */
    @Test
    void reactingWhileTheQuoteIsDeletedIsNotFound() throws Exception {
        String quote = keepQuote(davi, LATE, "Caio");

        try (Connection holder = DriverManager.getConnection(
                POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())) {
            holder.setAutoCommit(false);
            holder.createStatement().execute("delete from quotes where id = '" + quote + "'");
            CompletableFuture<Integer> reaction = inBackground(() -> react(bia, quote, "HAHA"));
            await().atMost(Duration.ofSeconds(10)).until(() -> waitingForLocks() == 1);
            holder.commit();

            assertThat(reaction.get()).isEqualTo(404);
        }
    }

    @Test
    void whoLeavesStaysInTheQuote() throws Exception {
        String quote = keepQuote(davi, LATE, "Caio");
        react(caio, quote, "SAD");
        leave("Caio");
        leave("Davi");

        assertThat(readQuote(bia, quote))
                .containsEntry("saidBy", "Caio")
                .containsEntry("keptBy", "Davi")
                .containsEntry("reactions", List.of(Map.of("kind", "SAD", "people", List.of("Caio"))));
    }

    private MockHttpServletResponse unreact(Cookie member, String quote) throws Exception {
        return as(member, delete("/api/quotes/" + quote + "/reaction"));
    }

    private MockHttpServletResponse remove(Cookie member, String quote) throws Exception {
        return as(member, delete("/api/quotes/" + quote));
    }
}
