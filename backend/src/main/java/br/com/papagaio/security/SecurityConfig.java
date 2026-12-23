package br.com.papagaio.security;

import br.com.papagaio.member.LoginAttempts;
import br.com.papagaio.member.Member;
import br.com.papagaio.member.MemberRepository;
import java.time.Clock;
import java.time.Duration;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.support.GenericConversionService;
import org.springframework.core.io.ResourceLoader;
import org.springframework.core.serializer.support.DeserializingConverter;
import org.springframework.core.serializer.support.SerializationFailedException;
import org.springframework.core.serializer.support.SerializingConverter;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.authentication.CredentialsExpiredException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.CsrfConfigurer;
import org.springframework.security.config.annotation.web.configurers.RequestCacheConfigurer;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
import org.springframework.security.web.header.writers.StaticHeadersWriter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.session.web.http.CookieSerializer;
import org.springframework.session.web.http.DefaultCookieSerializer;

@Configuration
class SecurityConfig {
    private static final String LOGIN_PATH = "/api/login";

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http, MemberRepository members, LoginAttempts loginAttempts) {
        RequestMatcher loginRequest =
                PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, LOGIN_PATH);
        return http
                .authorizeHttpRequests(requests -> requests
                        .requestMatchers("/api/csrf", LOGIN_PATH, "/api/access-links/*").permitAll()
                        .requestMatchers("/api/admin/**").access((authentication, request) ->
                                new AuthorizationDecision(findMember(members, authentication.get()).admin()))
                        .requestMatchers("/api/**").access((authentication, request) -> {
                            findMember(members, authentication.get());
                            return new AuthorizationDecision(true);
                        })
                        .anyRequest().permitAll())
                .formLogin(login -> login
                        .loginProcessingUrl(LOGIN_PATH)
                        .successHandler((request, response, authentication) ->
                                response.setStatus(HttpStatus.NO_CONTENT.value()))
                        .failureHandler((request, response, failure) ->
                                response.setStatus(statusFor(failure).value())))
                .addFilterBefore(
                        new LoginLimitFilter(loginRequest, loginAttempts), UsernamePasswordAuthenticationFilter.class)
                .logout(logout -> logout
                        .logoutUrl("/api/logout")
                        .logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler(HttpStatus.NO_CONTENT)))
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .csrf(CsrfConfigurer::spa)
                // Guardar a página pedida criaria uma sessão no banco para cada visitante.
                .requestCache(RequestCacheConfigurer::disable)
                .headers(headers -> headers
                        .contentSecurityPolicy(policy -> policy.policyDirectives("default-src 'self'"))
                        .referrerPolicy(referrer -> referrer.policy(ReferrerPolicy.NO_REFERRER))
                        .addHeaderWriter(new StaticHeadersWriter("X-Robots-Tag", "noindex, nofollow")))
                .build();
    }

    /**
     * Confere a sessão no banco a cada pedido. Apagar as sessões na troca de senha não basta: um login que já conferiu
     * a senha antiga pode gravar a dele logo depois. Sem uma sessão válida, a resposta é 401.
     */
    private static Member findMember(MemberRepository members, Authentication authentication) {
        if (authentication.getPrincipal() instanceof SessionMember session) {
            return members.findBySession(UUID.fromString(session.getUsername()), session.passwordVersion())
                    .orElseThrow(() -> new CredentialsExpiredException("a sessão não vale mais"));
        }
        throw new InsufficientAuthenticationException("é preciso entrar");
    }

    /** Banco fora do ar não é senha errada, e a tela precisa saber a diferença. */
    private static HttpStatus statusFor(AuthenticationException failure) {
        return failure instanceof AuthenticationServiceException
                ? HttpStatus.SERVICE_UNAVAILABLE
                : HttpStatus.UNAUTHORIZED;
    }

    @Bean
    UserDetailsService userDetailsService(MemberRepository members) {
        return username -> members.findByUsername(username)
                .map(SessionMember::new)
                .orElseThrow(() -> new UsernameNotFoundException("membro não encontrado"));
    }

    @Bean
    LoginAttempts loginAttempts() {
        return new LoginAttempts(Clock.systemUTC());
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(10);
    }

    @Bean
    CookieSerializer cookieSerializer(@Value("${spring.session.timeout}") Duration sessionTimeout) {
        DefaultCookieSerializer serializer = new DefaultCookieSerializer();
        serializer.setCookieName("session");
        serializer.setCookieMaxAge((int) sessionTimeout.toSeconds());
        serializer.setUseSecureCookie(true);
        serializer.setSameSite("Lax");
        return serializer;
    }

    /**
     * Converte os dados da sessão de e para o banco. Uma sessão gravada por outra versão do Spring pode ficar
     * ilegível. Nesse caso ela vale como vazia, e a pessoa só entra de novo.
     */
    @Bean
    GenericConversionService springSessionConversionService(ResourceLoader resourceLoader) {
        var deserializer = new DeserializingConverter(resourceLoader.getClassLoader());
        var conversionService = new GenericConversionService();
        conversionService.addConverter(Object.class, byte[].class, new SerializingConverter());
        conversionService.addConverter(byte[].class, Object.class, bytes -> {
            try {
                return deserializer.convert(bytes);
            } catch (SerializationFailedException unreadable) {
                return null;
            }
        });
        return conversionService;
    }
}
