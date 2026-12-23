package br.com.papagaio.member;

import br.com.papagaio.member.AccessLinkRepository.Recipient;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Para quem recebeu um link, sem login. O código vem no corpo, porque endereços ficam em registros de terceiros. */
@RestController
@RequestMapping("/api/access-links")
class AccessLinkController {
    private final AccessLinkService accessLinks;

    AccessLinkController(AccessLinkService accessLinks) {
        this.accessLinks = accessLinks;
    }

    @PostMapping("/check")
    Recipient check(@RequestParam String token) {
        return accessLinks.check(token);
    }

    @PostMapping("/use")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void use(@RequestParam String token, @RequestParam String username, @RequestParam String password) {
        accessLinks.use(token, username, password);
    }
}
