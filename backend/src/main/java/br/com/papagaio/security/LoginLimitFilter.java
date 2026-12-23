package br.com.papagaio.security;

import br.com.papagaio.member.LoginAttempts;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Objects;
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
        // O mesmo trim() do filtro de login do Spring, que tira também caracteres invisíveis. Sem ele, cada variação
        // de um nome seria contada à parte e entraria como a mesma pessoa.
        String username = Objects.requireNonNullElse(request.getParameter("username"), "").trim();
        // Conta antes de conferir a senha. Se contasse depois, tentativas simultâneas escapariam.
        if (!attempts.register(username)) {
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            return;
        }
        chain.doFilter(request, response);
        if (response.getStatus() == HttpStatus.NO_CONTENT.value()) {
            attempts.clear(username);
        } else if (response.getStatus() == HttpStatus.SERVICE_UNAVAILABLE.value()) {
            // Só desconta esta. Se perdoasse as anteriores, bastaria provocar uma falha para ganhar mais palpites.
            attempts.undo(username);
        }
    }
}
