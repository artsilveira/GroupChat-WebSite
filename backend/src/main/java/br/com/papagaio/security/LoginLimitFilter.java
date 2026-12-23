package br.com.papagaio.security;

import br.com.papagaio.member.LoginAttempts;
import br.com.papagaio.web.ClientAddress;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

/** Recusa o login de quem errou demais. Não é um componente: o Spring Boot o executaria também fora da ordem. */
class LoginLimitFilter extends OncePerRequestFilter {
    private final RequestMatcher loginRequest;
    private final LoginAttempts attempts;

    LoginLimitFilter(RequestMatcher loginRequest, LoginAttempts attempts) {
        this.loginRequest = loginRequest;
        this.attempts = attempts;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !loginRequest.matches(request);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String address = ClientAddress.of(request);
        // Conta antes de conferir a senha. Se contasse depois, tentativas simultâneas escapariam.
        if (!attempts.register(address)) {
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            return;
        }
        try {
            chain.doFilter(request, response);
        } finally {
            if (response.getStatus() != HttpStatus.UNAUTHORIZED.value()) {
                // Só desconta esta. Se perdoasse as anteriores, bastaria provocar uma falha, ou entrar na própria
                // conta, para ganhar mais palpites.
                attempts.undo(address);
            }
        }
    }
}
