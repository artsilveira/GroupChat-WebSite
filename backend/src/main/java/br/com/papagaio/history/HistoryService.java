package br.com.papagaio.history;

import static java.util.Comparator.comparing;
import static java.util.Comparator.reverseOrder;
import static java.util.stream.Collectors.partitioningBy;

import br.com.papagaio.GroupTime;
import br.com.papagaio.poll.PollService;
import br.com.papagaio.poll.PollView;
import br.com.papagaio.quote.QuoteService;
import br.com.papagaio.quote.QuoteView;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/** Junta frases e enquetes: o que entra em cada bloco do Início e na História, e em que ordem. */
@Service
class HistoryService {
    /** Uma frase ou uma enquete, nunca as duas. {@code date} é quando aconteceu. */
    record Item(LocalDate date, QuoteView quote, PollView poll) {
        static Item of(QuoteView quote) {
            return new Item(quote.date(), quote, null);
        }

        static Item of(PollView poll) {
            return new Item(GroupTime.dayOf(poll.closesAt()), null, poll);
        }

        private boolean yearOnly() {
            return quote != null && quote.yearOnly();
        }

        /** Quando virou novidade: ao ser guardada, revelada ou encerrada. */
        private Instant newsAt() {
            if (quote != null) {
                return quote.keptAt();
            }
            return poll.keptAt() != null ? poll.keptAt() : poll.closesAt();
        }
    }

    record Home(List<QuoteView> withYou, List<PollView> open, List<Item> news) {}

    private static final Comparator<Item> NEWEST_FIRST = comparing(Item::newsAt, reverseOrder());

    /** Pelo ano em que aconteceu. As que só têm o ano ficam depois das outras do mesmo ano. */
    private static final Comparator<Item> BY_DATE = comparing((Item item) -> item.date().getYear(), reverseOrder())
            .thenComparing(Item::yearOnly)
            .thenComparing(Item::date, reverseOrder())
            .thenComparing(NEWEST_FIRST);

    private final QuoteService quotes;
    private final PollService polls;
    private final TransactionTemplate transaction;

    HistoryService(QuoteService quotes, PollService polls, TransactionTemplate transaction) {
        this.quotes = quotes;
        this.polls = polls;
        this.transaction = transaction;
    }

    List<Item> history(UUID viewer) {
        return transaction.execute(status -> Stream.concat(
                        quotes.findAll(viewer).stream().map(Item::of),
                        polls.findForHistory(viewer).stream().map(Item::of))
                .sorted(BY_DATE).toList());
    }

    /** Na mesma transação, now() não anda: uma enquete que encerra no meio não aparece em dois blocos nem some. */
    Home home(UUID viewer) {
        return transaction.execute(status -> {
            Map<Boolean, List<QuoteView>> byWithYou =
                    quotes.findForHome(viewer).stream().collect(partitioningBy(QuoteView::withYou));
            Map<Boolean, List<PollView>> byOpen =
                    polls.findForHome(viewer).stream().collect(partitioningBy(PollView::open));
            List<Item> news = Stream.concat(
                            byWithYou.get(false).stream().map(Item::of), byOpen.get(false).stream().map(Item::of))
                    .sorted(NEWEST_FIRST).toList();
            return new Home(byWithYou.get(true), byOpen.get(true), news);
        });
    }
}
