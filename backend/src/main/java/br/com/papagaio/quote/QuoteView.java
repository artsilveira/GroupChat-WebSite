package br.com.papagaio.quote;

import br.com.papagaio.quote.QuoteRepository.Quote;
import br.com.papagaio.quote.QuoteRepository.Reaction;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/** Uma frase já revelada, como uma pessoa a vê. */
public record QuoteView(
        UUID id,
        String text,
        String saidBy,
        String keptBy,
        Instant keptAt,
        String context,
        LocalDate date,
        boolean yearOnly,
        boolean canDelete,
        List<Reactions> reactions,
        ReactionKind myReaction) {

    /** Quem usou uma reação. As que ninguém usou não entram. */
    record Reactions(ReactionKind kind, List<String> people) {}

    static QuoteView of(Quote quote, List<Reaction> reactions, UUID viewer, boolean admin) {
        List<Reactions> byKind = Arrays.stream(ReactionKind.values())
                .map(kind -> new Reactions(kind, reactions.stream()
                        .filter(reaction -> reaction.kind() == kind).map(Reaction::person).toList()))
                .filter(used -> !used.people().isEmpty())
                .toList();
        ReactionKind mine = reactions.stream()
                .filter(reaction -> reaction.memberId().equals(viewer)).map(Reaction::kind).findFirst().orElse(null);
        return new QuoteView(
                quote.id(), quote.text(), quote.saidBy(), quote.keptBy(), quote.keptAt(), quote.context(),
                quote.saidOn(), quote.yearOnly(), quote.canBeDeletedBy(viewer, admin), byKind, mine);
    }
}
