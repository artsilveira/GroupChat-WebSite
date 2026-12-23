package br.com.papagaio.member;

import br.com.papagaio.member.AccessLinkRepository.Recipient;
import br.com.papagaio.web.ClientAddress;
import jakarta.servlet.http.HttpServletRequest;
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
    private final LoginAttempts loginAttempts;

    AccessLinkController(AccessLinkService accessLinks, LoginAttempts loginAttempts) {
        this.accessLinks = accessLinks;
        this.loginAttempts = loginAttempts;
    }

    @PostMapping("/check")
    Recipient check(@RequestParam String token) {
        return accessLinks.check(token);
    }

    @PostMapping("/use")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void use(
            @RequestParam String token,
            @RequestParam String username,
            @RequestParam String password,
            HttpServletRequest request) {
        accessLinks.use(token, username, password);
        // Quem esqueceu a senha pode ter errado até ser bloqueado, e a tela faz o login logo em seguida.
        loginAttempts.clear(ClientAddress.of(request));
    }
}
