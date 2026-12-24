package br.com.papagaio.poll;

import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/polls")
class PollController {
    record NewPoll(UUID id) {}

    private final PollService polls;

    PollController(PollService polls) {
        this.polls = polls;
    }

    @GetMapping("/{id}")
    PollView poll(@PathVariable UUID id, Authentication member) {
        return polls.find(id, idOf(member));
    }

    @PostMapping
    NewPoll create(
            @RequestParam PollKind kind,
            @RequestParam String question,
            @RequestParam MultiValueMap<String, String> form,
            Authentication member) {
        return new NewPoll(polls.create(idOf(member), kind, question, optionsOf(form)));
    }

    @PostMapping("/{id}/edit")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void edit(
            @PathVariable UUID id,
            @RequestParam String question,
            @RequestParam MultiValueMap<String, String> form,
            Authentication member) {
        polls.edit(id, idOf(member), question, optionsOf(form));
    }

    @PostMapping("/{id}/vote")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void vote(@PathVariable UUID id, @RequestParam UUID option, Authentication member) {
        polls.vote(id, idOf(member), option);
    }

    @PostMapping("/{id}/close")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void close(@PathVariable UUID id, Authentication member) {
        polls.close(id, idOf(member));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable UUID id, Authentication member) {
        polls.delete(id, idOf(member));
    }

    @PostMapping("/{id}/keep")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void keep(@PathVariable UUID id, Authentication member) {
        polls.keep(id, idOf(member));
    }

    @DeleteMapping("/{id}/keep")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void undoKeep(@PathVariable UUID id, Authentication member) {
        polls.undoKeep(id, idOf(member));
    }

    /** Um parâmetro List<String> separaria pelas vírgulas uma opção que chegasse sozinha. */
    private static List<String> optionsOf(MultiValueMap<String, String> form) {
        return form.getOrDefault("option", List.of());
    }

    private static UUID idOf(Authentication member) {
        return UUID.fromString(member.getName());
    }
}
