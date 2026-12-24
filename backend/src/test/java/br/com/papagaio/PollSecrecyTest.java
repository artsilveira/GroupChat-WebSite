package br.com.papagaio;

import static java.util.Arrays.asList;
import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** "Quem do grupo?" nunca revela quem votou em quem, nem os totais antes da hora. As opções são Arthur, Bia, Caio e Davi. */
class PollSecrecyTest extends GroupTestBase {
    private String poll;

    @BeforeEach
    void createPoll() throws Exception {
        poll = createWhoDeserves(davi, "Quem mais atrasa?");
    }

    @Test
    void openPollRevealsOnlyHowManyVoted() throws Exception {
        vote(bia, poll, "Caio");
        vote(caio, poll, "Caio");
        vote(davi, poll, "Bia");

        for (Cookie viewer : List.of(arthur, bia, davi)) {
            for (Map<String, Object> seen : List.of(read(viewer, poll), list(viewer).getFirst())) {
                assertThat(seen).containsEntry("open", true).containsEntry("votes", 3);
                assertThat(ofOptions(seen, "votes")).containsExactly(null, null, null, null);
                assertThat(ofOptions(seen, "voters")).containsExactly(null, null, null, null);
            }
        }
    }

    /** Compara o texto inteiro: se algo mudasse junto com os votos, daria para descobrir alguma coisa. */
    @Test
    void openPollLooksTheSameWhateverTheVotes() throws Exception {
        vote(bia, poll, "Caio");
        vote(caio, poll, "Caio");
        vote(davi, poll, "Bia");
        String alone = textOf(arthur, "/api/polls/" + poll);
        String listed = textOf(arthur, "/api/polls");

        vote(bia, poll, "Davi");
        vote(caio, poll, "Arthur");
        vote(davi, poll, "Davi");

        assertThat(textOf(arthur, "/api/polls/" + poll)).isEqualTo(alone);
        assertThat(textOf(arthur, "/api/polls")).isEqualTo(listed);
    }

    @Test
    void closedPollRevealsOnlyTotals() throws Exception {
        vote(bia, poll, "Caio");
        vote(caio, poll, "Caio");
        vote(davi, poll, "Bia");
        closedDaysAgo(poll, 1);
        String result = textOf(arthur, "/api/polls/" + poll);

        assertThat(ofOptions(read(arthur, poll), "votes")).containsExactly(0, 1, 2, 0);
        assertThat(ofOptions(read(arthur, poll), "voters")).containsExactly(null, null, null, null);

        // Os mesmos totais com os votos trocados entre as pessoas.
        jdbc.sql("update polls set closes_at = now() + interval '1 day'").update();
        vote(bia, poll, "Bia");
        vote(davi, poll, "Caio");
        jdbc.sql("update polls set closes_at = :closesAt::timestamptz")
                .param("closesAt", JsonPath.<String>read(result, "$.closesAt")).update();
        assertThat(textOf(arthur, "/api/polls/" + poll)).isEqualTo(result);
    }

    @Test
    void fewerThanThreeVotesRevealNothing() throws Exception {
        vote(bia, poll, "Caio");
        vote(caio, poll, "Caio");
        close(davi, poll);

        for (Map<String, Object> seen : List.of(read(davi, poll), list(arthur).getFirst())) {
            assertThat(seen).containsEntry("open", false).containsEntry("votes", 2);
            assertThat(ofOptions(seen, "votes")).containsExactly(null, null, null, null);
            assertThat(ofOptions(seen, "voters")).containsExactly(null, null, null, null);
        }
    }

    @Test
    void eachPersonSeesOnlyTheirOwnVote() throws Exception {
        vote(bia, poll, "Caio");
        vote(caio, poll, "Davi");

        assertThat(asList(read(bia, poll).get("myOption"), read(caio, poll).get("myOption"),
                read(davi, poll).get("myOption"), read(arthur, poll).get("myOption")))
                .containsExactly(optionId(poll, "Caio"), optionId(poll, "Davi"), null, null);
    }
}
