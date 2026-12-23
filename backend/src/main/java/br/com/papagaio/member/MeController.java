package br.com.papagaio.member;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.session.web.http.CookieSerializer;
import org.springframework.session.web.http.CookieSerializer.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
class MeController {
    record Me(String displayName, boolean admin) {}

    private final MemberRepository members;
    private final CookieSerializer cookieSerializer;

    MeController(MemberRepository members, CookieSerializer cookieSerializer) {
        this.members = members;
        this.cookieSerializer = cookieSerializer;
    }

    @GetMapping("/api/me")
    Me me(Authentication authentication, HttpServletRequest request, HttpServletResponse response) {
        Member member = members.findById(UUID.fromString(authentication.getName()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        renewCookie(request, response);
        return new Me(member.displayName(), member.admin());
    }

    /** O Spring Session só envia o cookie no login. Sem isto, os 90 dias não se renovariam com o uso. */
    private void renewCookie(HttpServletRequest request, HttpServletResponse response) {
        cookieSerializer.writeCookieValue(new CookieValue(request, response, request.getSession().getId()));
    }
}
