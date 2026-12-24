package br.com.papagaio.quote;

import br.com.papagaio.quote.QuoteRepository.NewQuote;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/quotes")
class QuoteController {
    record Created(UUID id) {}

    private final QuoteService quotes;

    QuoteController(QuoteService quotes) {
        this.quotes = quotes;
    }

    @GetMapping("/{id}")
    QuoteView quote(@PathVariable UUID id, Authentication member) {
        return quotes.find(id, idOf(member));
    }

    /** Com outras duas pessoas em {@code other}, vira "Quem disse isso?", e o código devolvido é o da enquete. */
    @PostMapping
    Created create(
            @RequestParam String text,
            @RequestParam UUID saidBy,
            @RequestParam(defaultValue = "") String context,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate day,
            @RequestParam(required = false) Integer year,
            @RequestParam(defaultValue = "") List<UUID> other,
            Authentication member) {
        NewQuote quote = QuoteService.validQuote(text, saidBy, context, day, year);
        return new Created(
                other.isEmpty() ? quotes.keep(idOf(member), quote) : quotes.ask(idOf(member), quote, other));
    }

    @PostMapping("/{id}/seen")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void markSeen(@PathVariable UUID id, Authentication member) {
        quotes.markSeen(id, idOf(member));
    }

    @PostMapping("/{id}/reaction")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void react(@PathVariable UUID id, @RequestParam ReactionKind kind, Authentication member) {
        quotes.react(id, idOf(member), kind);
    }

    @DeleteMapping("/{id}/reaction")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void removeReaction(@PathVariable UUID id, Authentication member) {
        quotes.removeReaction(id, idOf(member));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable UUID id, Authentication member) {
        quotes.delete(id, idOf(member));
    }

    private static UUID idOf(Authentication member) {
        return UUID.fromString(member.getName());
    }
}
