package br.com.papagaio.quote;

import br.com.papagaio.GroupTime;
import br.com.papagaio.member.MemberRepository;
import br.com.papagaio.poll.PollRepository;
import br.com.papagaio.poll.PollRepository.Choice;
import br.com.papagaio.poll.PollRepository.Vote;
import br.com.papagaio.quote.QuoteRepository.NewQuote;
import br.com.papagaio.quote.QuoteRepository.Quote;
import br.com.papagaio.quote.QuoteRepository.Reaction;
import br.com.papagaio.quote.QuoteView.Result;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

@Service
public class QuoteService {
    private static final int MAX_TEXT_LENGTH = 300;
    private static final int MAX_CONTEXT_LENGTH = 200;
    /** Quem digita "24" no lugar de "2024" recebe um aviso, e não uma frase do Império Romano. */
    private static final int FIRST_YEAR = 1900;

    private final QuoteRepository quotes;
    private final PollRepository polls;
    private final MemberRepository members;
    private final TransactionTemplate transaction;

    QuoteService(
            QuoteRepository quotes, PollRepository polls, MemberRepository members, TransactionTemplate transaction) {
        this.quotes = quotes;
        this.polls = polls;
        this.members = members;
        this.transaction = transaction;
    }

    QuoteView find(UUID quote, UUID viewer) {
        return view(List.of(findRevealed(quote)), viewer).getFirst();
    }

    public List<QuoteView> findAll(UUID viewer) {
        return view(quotes.findAll(), viewer);
    }

    /** As que esperam em "Com você" e as novidades, da mais nova para a mais antiga. */
    public List<QuoteView> findForHome(UUID viewer) {
        return view(quotes.findForHome(viewer), viewer);
    }

    private List<QuoteView> view(List<Quote> found, UUID viewer) {
        if (found.isEmpty()) {
            return List.of();
        }
        List<UUID> ids = found.stream().map(Quote::id).toList();
        Map<UUID, List<Reaction>> reactions =
                quotes.findReactions(ids).stream().collect(Collectors.groupingBy(Reaction::quoteId));
        Map<UUID, Result> results = resultsOf(found);
        boolean admin = members.isAdmin(viewer);
        return found.stream()
                .map(quote -> QuoteView.of(
                        quote, results.get(quote.id()), reactions.getOrDefault(quote.id(), List.of()), viewer, admin))
                .toList();
    }

    /** O resultado das frases que vieram de "Quem disse isso?". */
    private Map<UUID, Result> resultsOf(List<Quote> found) {
        List<Quote> asked = found.stream().filter(quote -> quote.pollId() != null).toList();
        if (asked.isEmpty()) {
            return Map.of();
        }
        List<UUID> ids = asked.stream().map(Quote::pollId).toList();
        Map<UUID, List<Choice>> choices =
                polls.findChoices(ids).stream().collect(Collectors.groupingBy(Choice::pollId));
        Map<UUID, List<Vote>> votes = polls.findVotes(ids).stream().collect(Collectors.groupingBy(Vote::pollId));
        return asked.stream().collect(Collectors.toMap(Quote::id, quote -> Result.of(
                quote, choices.get(quote.pollId()), votes.getOrDefault(quote.pollId(), List.of()))));
    }

    UUID keep(UUID keeper, NewQuote quote) {
        require(members.areActive(Set.of(quote.saidBy())));
        return quotes.create(keeper, quote);
    }

    /** Pergunta "Quem disse isso?" entre quem disse e outras duas pessoas. Devolve o código da enquete. */
    UUID ask(UUID author, NewQuote quote, List<UUID> others) {
        Set<UUID> people = new HashSet<>(others);
        people.add(quote.saidBy());
        require(others.size() == 2 && people.size() == 3 && members.areActive(people));
        return transaction.execute(status -> polls.createWhoSaid(author, quotes.create(author, quote), people));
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
        transaction.executeWithoutResult(status -> {
            polls.lockWhoSaid(quote);
            if (!quotes.delete(quote)) {
                throw notFound();
            }
        });
    }

    private Quote findRevealed(UUID quote) {
        return quotes.find(quote).orElseThrow(QuoteService::notFound);
    }

    /** Sem dia nem ano, foi dita hoje. */
    static NewQuote validQuote(String text, UUID saidBy, String context, LocalDate day, Integer year) {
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
