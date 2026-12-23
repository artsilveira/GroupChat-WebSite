package br.com.papagaio.member;

import br.com.papagaio.member.AccessLinkRepository.Invite;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** O SecurityConfig só deixa o administrador chegar aqui. */
@RestController
@RequestMapping("/api/admin")
class AdminController {
    private static final int MAX_NAME_LENGTH = 40;

    /** O código do link novo. Ele só aparece nesta resposta. */
    record NewLink(String token) {}

    private final MemberRepository members;
    private final AccessLinkRepository links;
    private final AccessLinkService accessLinks;
    private final TransactionTemplate transaction;

    AdminController(
            MemberRepository members,
            AccessLinkRepository links,
            AccessLinkService accessLinks,
            TransactionTemplate transaction) {
        this.members = members;
        this.links = links;
        this.accessLinks = accessLinks;
        this.transaction = transaction;
    }

    @GetMapping("/invites")
    List<Invite> invites() {
        return links.findInvites();
    }

    @PostMapping("/invites")
    NewLink invite(@RequestParam String name) {
        String invitedName = name.strip();
        if (invitedName.isEmpty() || invitedName.length() > MAX_NAME_LENGTH) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        return new NewLink(accessLinks.invite(members.findOnlyGroupId(), invitedName));
    }

    @DeleteMapping("/invites/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void cancelInvite(@PathVariable UUID id) {
        links.deleteInvite(id);
    }

    @PostMapping("/members/{id}/new-password")
    NewLink newPassword(@PathVariable UUID id) {
        Member member = members.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return new NewLink(accessLinks.newPassword(member));
    }

    @DeleteMapping("/members/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void removeMember(@PathVariable UUID id, Authentication admin) {
        // O grupo ficaria sem ninguém para convidar nem recuperar senhas.
        if (id.toString().equals(admin.getName())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
        transaction.executeWithoutResult(status -> {
            members.leave(id);
            members.endSessions(id);
            links.deleteNewPasswordLink(id);
        });
    }
}
