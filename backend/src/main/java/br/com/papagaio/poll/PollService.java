package br.com.papagaio.poll;

import br.com.papagaio.member.MemberRepository;
import br.com.papagaio.poll.PollRepository.Choice;
import br.com.papagaio.poll.PollRepository.Locked;
import br.com.papagaio.poll.PollRepository.Poll;
import br.com.papagaio.poll.PollRepository.Vote;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PollService {
    private static final int MAX_QUESTION_LENGTH = 140;
    private static final int MAX_OPTION_LENGTH = 80;
    private static final int MIN_OPTIONS = 2;
    private static final int MAX_OPTIONS = 10;

    private final PollRepository polls;
    private final MemberRepository members;
    private final TransactionTemplate transaction;

    PollService(PollRepository polls, MemberRepository members, TransactionTemplate transaction) {
        this.polls = polls;
        this.members = members;
        this.transaction = transaction;
    }

    PollView find(UUID poll, UUID viewer) {
        Poll found = polls.find(poll).orElseThrow(PollService::notFound);
        return view(List.of(found), viewer).getFirst();
    }

    /** As abertas e as novidades. */
    public List<PollView> findForHome(UUID viewer) {
        return view(polls.findForHome(), viewer);
    }

    public List<PollView> findForHistory(UUID viewer) {
        return view(polls.findForHistory(PollView.MIN_SECRET_VOTES), viewer);
    }

    private List<PollView> view(List<Poll> found, UUID viewer) {
        if (found.isEmpty()) {
            return List.of();
        }
        List<UUID> ids = found.stream().map(Poll::id).toList();
        Map<UUID, List<Choice>> choices =
                polls.findChoices(ids).stream().collect(Collectors.groupingBy(Choice::pollId));
        Map<UUID, List<Vote>> votes = polls.findVotes(ids).stream().collect(Collectors.groupingBy(Vote::pollId));
        return found.stream()
                .map(poll -> PollView.of(
                        poll, choices.get(poll.id()), votes.getOrDefault(poll.id(), List.of()), viewer))
                .toList();
    }

    UUID create(UUID author, PollKind kind, String question, List<String> options) {
        // "Quem disse isso?" nasce de uma frase.
        require(kind != PollKind.WHO_SAID);
        String validQuestion = validQuestion(question);
        List<String> labels = kind == PollKind.COMMON ? validOptions(options) : List.of();
        return transaction.execute(status -> {
            UUID poll = polls.create(author, kind, validQuestion);
            if (kind == PollKind.COMMON) {
                polls.addOptions(poll, labels);
            } else {
                polls.addMembersAsOptions(poll);
            }
            return poll;
        });
    }

    /** Só até o primeiro voto, para ninguém ter votado em algo que mudou. */
    void edit(UUID poll, UUID member, String question, List<String> options) {
        transaction.executeWithoutResult(status -> {
            Locked current = lockAsAuthor(poll, member);
            require(current.kind() != PollKind.WHO_SAID);
            if (!current.open() || polls.hasVotes(poll)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT);
            }
            polls.changeQuestion(poll, validQuestion(question));
            if (current.kind() == PollKind.COMMON) {
                List<String> labels = validOptions(options);
                polls.removeOptions(poll);
                polls.addOptions(poll, labels);
            }
        });
    }

    void vote(UUID poll, UUID member, UUID option) {
        transaction.executeWithoutResult(status -> {
            if (!lock(poll).open()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT);
            }
            if (!polls.vote(poll, member, option)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
            }
        });
    }

    void close(UUID poll, UUID member) {
        transaction.executeWithoutResult(status -> {
            if (lockAsAuthor(poll, member).open()) {
                polls.close(poll);
            }
        });
    }

    void delete(UUID poll, UUID member) {
        transaction.executeWithoutResult(status -> {
            boolean author = lock(poll).authorId().equals(member);
            if (!author && !members.isAdmin(member)) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN);
            }
            polls.delete(poll);
        });
    }

    /** Guarda na História. Só enquete comum: as outras entram sozinhas. */
    void keep(UUID poll, UUID member) {
        transaction.executeWithoutResult(status -> {
            Locked current = lock(poll);
            require(current.kind() == PollKind.COMMON);
            if (current.open() || !polls.hasVotes(poll)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT);
            }
            polls.keep(poll, member);
        });
    }

    void undoKeep(UUID poll, UUID member) {
        transaction.executeWithoutResult(status -> {
            Locked current = lock(poll);
            if (current.keptBy() == null) {
                return;
            }
            if (!member.equals(current.keptBy()) && !member.equals(current.authorId())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN);
            }
            polls.undoKeep(poll);
        });
    }

    private Locked lockAsAuthor(UUID poll, UUID member) {
        Locked current = lock(poll);
        if (!current.authorId().equals(member)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return current;
    }

    private Locked lock(UUID poll) {
        return polls.lock(poll).orElseThrow(PollService::notFound);
    }

    private static String validQuestion(String question) {
        String text = question.strip();
        require(!text.isEmpty() && text.length() <= MAX_QUESTION_LENGTH);
        return text;
    }

    /** Os campos que ficaram vazios na tela não contam. */
    private static List<String> validOptions(List<String> options) {
        List<String> labels = options.stream().map(String::strip).filter(label -> !label.isEmpty()).toList();
        require(labels.size() >= MIN_OPTIONS && labels.size() <= MAX_OPTIONS);
        require(labels.stream().allMatch(label -> label.length() <= MAX_OPTION_LENGTH));
        require(labels.stream().map(label -> label.toLowerCase(Locale.ROOT)).distinct().count() == labels.size());
        return labels;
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
