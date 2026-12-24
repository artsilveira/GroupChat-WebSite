package br.com.papagaio.poll;

import br.com.papagaio.poll.PollRepository.Choice;
import br.com.papagaio.poll.PollRepository.Poll;
import br.com.papagaio.poll.PollRepository.Vote;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** O que uma pessoa pode ver de uma enquete. É o único lugar que decide se os votos e os nomes aparecem. */
public record PollView(
        UUID id,
        PollKind kind,
        String question,
        String quote,
        UUID quoteId,
        String author,
        boolean mine,
        boolean open,
        Instant closesAt,
        int votes,
        UUID myOption,
        List<Option> options,
        String keptBy,
        Instant keptAt,
        boolean canUnkeep) {

    /** Com menos votos que isto, o total de "Quem do grupo?" entregaria quem votou em quem. */
    static final int MIN_SECRET_VOTES = 3;

    /** O que cada tipo deixa ver. Um tipo novo não compila até alguém decidir. */
    private static boolean showsTotals(Poll poll, int votes) {
        return switch (poll.kind()) {
            case COMMON -> true;
            case WHO_DESERVES -> !poll.open() && votes >= MIN_SECRET_VOTES;
            case WHO_SAID -> false;
        };
    }

    private static boolean showsVoters(Poll poll) {
        return switch (poll.kind()) {
            case COMMON -> true;
            case WHO_DESERVES, WHO_SAID -> false;
        };
    }

    /** {@code votes} e {@code voters} são nulos quando a pessoa ainda não pode ver, ou nunca vai poder. */
    record Option(UUID id, String label, Integer votes, List<String> voters) {}

    static PollView of(Poll poll, List<Choice> choices, List<Vote> votes, UUID viewer) {
        boolean showTotals = showsTotals(poll, votes.size());
        boolean showVoters = showsVoters(poll);
        List<Option> options = choices.stream().map(choice -> {
            List<String> voters = votes.stream()
                    .filter(vote -> vote.optionId().equals(choice.id())).map(Vote::voter).toList();
            return new Option(
                    choice.id(), choice.label(), showTotals ? voters.size() : null, showVoters ? voters : null);
        }).toList();
        UUID myOption = votes.stream()
                .filter(vote -> vote.memberId().equals(viewer)).map(Vote::optionId).findFirst().orElse(null);
        boolean author = poll.authorId().equals(viewer);
        return new PollView(
                poll.id(), poll.kind(), poll.question(), poll.quote(), poll.quoteId(), poll.author(),
                author, poll.open(), poll.closesAt(), votes.size(), myOption, options, poll.keptBy(), poll.keptAt(),
                poll.keptById() != null && (author || poll.keptById().equals(viewer)));
    }
}
