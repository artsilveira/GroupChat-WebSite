package br.com.papagaio.poll;

import br.com.papagaio.poll.PollRepository.Choice;
import br.com.papagaio.poll.PollRepository.Poll;
import br.com.papagaio.poll.PollRepository.Vote;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** O que uma pessoa pode ver de uma enquete. É o único lugar que decide se os votos e os nomes aparecem. */
record PollView(
        UUID id,
        PollKind kind,
        String question,
        String author,
        boolean mine,
        boolean open,
        Instant closesAt,
        int votes,
        UUID myOption,
        List<Option> options) {

    /** Com menos votos que isto, o total de "Quem do grupo?" entregaria quem votou em quem. */
    private static final int MIN_SECRET_VOTES = 3;

    /** {@code votes} e {@code voters} são nulos quando a pessoa ainda não pode ver, ou nunca vai poder. */
    record Option(UUID id, String label, Integer votes, List<String> voters) {}

    static PollView of(Poll poll, List<Choice> choices, List<Vote> votes, UUID viewer) {
        boolean secret = poll.kind() == PollKind.WHO_DESERVES;
        boolean showTotals = !secret || (!poll.open() && votes.size() >= MIN_SECRET_VOTES);
        List<Option> options = choices.stream().map(choice -> {
            List<String> voters = votes.stream()
                    .filter(vote -> vote.optionId().equals(choice.id())).map(Vote::voter).toList();
            return new Option(
                    choice.id(), choice.label(), showTotals ? voters.size() : null, secret ? null : voters);
        }).toList();
        UUID myOption = votes.stream()
                .filter(vote -> vote.memberId().equals(viewer)).map(Vote::optionId).findFirst().orElse(null);
        return new PollView(
                poll.id(), poll.kind(), poll.question(), poll.author(), poll.authorId().equals(viewer),
                poll.open(), poll.closesAt(), votes.size(), myOption, options);
    }
}
