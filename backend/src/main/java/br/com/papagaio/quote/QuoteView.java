package br.com.papagaio.quote;

import br.com.papagaio.poll.PollRepository.Choice;
import br.com.papagaio.poll.PollRepository.Vote;
import br.com.papagaio.quote.QuoteRepository.Quote;
import br.com.papagaio.quote.QuoteRepository.Reaction;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Uma frase já revelada, como uma pessoa a vê. {@code mine} é a que ela guardou, e {@code withYou} a que ela disse e
 * ainda não abriu.
 */
public record QuoteView(
        UUID id,
        String text,
        String saidBy,
        String keptBy,
        Instant keptAt,
        String context,
        LocalDate date,
        boolean yearOnly,
        Result result,
        boolean mine,
        boolean withYou,
        boolean canDelete,
        List<Reactions> reactions,
        ReactionKind myReaction) {

    /** Quem usou uma reação. As que ninguém usou não entram. */
    record Reactions(ReactionKind kind, List<String> people) {}

    /** O resultado de "Quem disse isso?". O total só conta quem não sabia a resposta. */
    record Result(int right, int total, List<Option> options, List<ApartVote> apart) {
        record Option(String label, boolean answer, List<String> voters) {}

        /** O voto de quem perguntou ou de quem disse, que servia só para disfarçar. */
        record ApartVote(String person, boolean asked, boolean said, String vote) {}

        static Result of(Quote quote, List<Choice> choices, List<Vote> votes) {
            Map<Boolean, List<Vote>> byKnowing = votes.stream().collect(Collectors.partitioningBy(
                    vote -> vote.memberId().equals(quote.saidById()) || vote.memberId().equals(quote.keptById())));
            List<Vote> guesses = byKnowing.get(false);
            List<Option> options = choices.stream()
                    .map(choice -> new Option(
                            choice.label(), choice.memberId().equals(quote.saidById()), votersOf(choice, guesses)))
                    .toList();
            Map<UUID, String> labels = choices.stream().collect(Collectors.toMap(Choice::id, Choice::label));
            List<ApartVote> apart = byKnowing.get(true).stream()
                    .map(vote -> new ApartVote(
                            vote.voter(), vote.memberId().equals(quote.keptById()),
                            vote.memberId().equals(quote.saidById()), labels.get(vote.optionId())))
                    .toList();
            int right = options.stream().filter(Option::answer).mapToInt(option -> option.voters().size()).sum();
            return new Result(right, guesses.size(), options, apart);
        }

        private static List<String> votersOf(Choice choice, List<Vote> votes) {
            return votes.stream().filter(vote -> vote.optionId().equals(choice.id())).map(Vote::voter).toList();
        }
    }

    static QuoteView of(Quote quote, Result result, List<Reaction> reactions, UUID viewer, boolean admin) {
        List<Reactions> byKind = Arrays.stream(ReactionKind.values())
                .map(kind -> new Reactions(kind, reactions.stream()
                        .filter(reaction -> reaction.kind() == kind).map(Reaction::person).toList()))
                .filter(used -> !used.people().isEmpty())
                .toList();
        ReactionKind myReaction = reactions.stream()
                .filter(reaction -> reaction.memberId().equals(viewer)).map(Reaction::kind).findFirst().orElse(null);
        boolean withYou = quote.saidById().equals(viewer) && !quote.seen();
        return new QuoteView(
                quote.id(), quote.text(), quote.saidBy(), quote.keptBy(), quote.keptAt(), quote.context(),
                quote.saidOn(), quote.yearOnly(), result, quote.keptById().equals(viewer), withYou,
                quote.canBeDeletedBy(viewer, admin), byKind, myReaction);
    }
}
