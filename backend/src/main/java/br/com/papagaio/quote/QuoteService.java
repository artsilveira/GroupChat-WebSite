package br.com.papagaio.quote;

import br.com.papagaio.GroupTime;
import br.com.papagaio.member.MemberRepository;
import br.com.papagaio.quote.QuoteRepository.NewQuote;
import br.com.papagaio.quote.QuoteRepository.Quote;
import br.com.papagaio.quote.QuoteRepository.Reaction;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
class QuoteService {
    private static final int MAX_TEXT_LENGTH = 300;
    private static final int MAX_CONTEXT_LENGTH = 200;
    /** Quem digita "24" no lugar de "2024" recebe um aviso, e não uma frase do Império Romano. */
    private static final int FIRST_YEAR = 1900;

    private final QuoteRepository quotes;
    private final MemberRepository members;

    QuoteService(QuoteRepository quotes, MemberRepository members) {
        this.quotes = quotes;
        this.members = members;
    }

    QuoteView find(UUID quote, UUID viewer) {
        return view(List.of(findRevealed(quote)), viewer).getFirst();
    }

    private List<QuoteView> view(List<Quote> found, UUID viewer) {
        List<UUID> ids = found.stream().map(Quote::id).toList();
        Map<UUID, List<Reaction>> reactions =
                quotes.findReactions(ids).stream().collect(Collectors.groupingBy(Reaction::quoteId));
        boolean admin = members.isAdmin(viewer);
        return found.stream()
                .map(quote -> QuoteView.of(quote, reactions.getOrDefault(quote.id(), List.of()), viewer, admin))
                .toList();
    }

    UUID keep(UUID keeper, String text, UUID saidBy, String context, LocalDate day, Integer year) {
        NewQuote quote = validQuote(text, saidBy, context, day, year);
        require(members.areActive(Set.of(saidBy)));
        return quotes.create(keeper, quote);
    }

    void react(UUID quote, UUID member, ReactionKind kind) {
        if (!quotes.react(quote, member, kind)) {
            throw notFound();
        }
    }

    void removeReaction(UUID quote, UUID member) {
        quotes.removeReaction(quote, member);
    }

    void markSeen(UUID quote, UUID member) {
        quotes.markSeen(quote, member);
    }

    void delete(UUID quote, UUID member) {
        if (!findRevealed(quote).canBeDeletedBy(member, members.isAdmin(member))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        quotes.delete(quote);
    }

    private Quote findRevealed(UUID quote) {
        return quotes.find(quote).orElseThrow(QuoteService::notFound);
    }

    /** Sem dia nem ano, foi dita hoje. */
    private static NewQuote validQuote(String text, UUID saidBy, String context, LocalDate day, Integer year) {
        String validText = text.strip();
        String validContext = context.strip();
        LocalDate today = GroupTime.dayOf(Instant.now());
        require(!validText.isEmpty() && validText.length() <= MAX_TEXT_LENGTH);
        require(validContext.length() <= MAX_CONTEXT_LENGTH);
        require(day == null || year == null);
        require(year == null || (year >= FIRST_YEAR && year <= today.getYear()));
        require(day == null || (day.getYear() >= FIRST_YEAR && !day.isAfter(today)));
        LocalDate saidOn = year != null ? LocalDate.of(year, 1, 1) : day != null ? day : today;
        return new NewQuote(
                validText, saidBy, validContext.isEmpty() ? null : validContext, saidOn, year != null);
    }

    private static void require(boolean valid) {
        if (!valid) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
}
