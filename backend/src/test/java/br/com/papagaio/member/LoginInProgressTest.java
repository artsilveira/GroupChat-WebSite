package br.com.papagaio.member;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import br.com.papagaio.IntegrationTest;
import jakarta.servlet.http.Cookie;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.transaction.support.TransactionTemplate;

/** Um login que já conferiu a senha antiga, mas só grava a sessão depois que as sessões foram apagadas. */
class LoginInProgressTest extends IntegrationTest {
    @Autowired private AccessLinkService accessLinks;
    @Autowired private MemberRepository members;
    @Autowired private TransactionTemplate transaction;

    @Test
    void doesNotSurviveANewPassword() throws Exception {
        UUID ana = insertMember("ana");
        String token = accessLinks.newPassword(members.findById(ana).orElseThrow());

        Cookie session = loginDuring(() -> accessLinks.use(token, "", "outra-senha-comprida"));

        assertThat(statusOf("/api/me", session)).isEqualTo(401);
        assertThat(statusOf("/api/members", session)).isEqualTo(401);
    }

    @Test
    void doesNotSurviveARemoval() throws Exception {
        UUID ana = insertMember("ana");

        Cookie session = loginDuring(() -> {
            members.leave(ana);
            members.endSessions(ana);
        });

        assertThat(statusOf("/api/me", session)).isEqualTo(401);
        assertThat(statusOf("/api/members", session)).isEqualTo(401);
    }

    /** Tranca a gravação de sessões, espera o login chegar nela e só então faz a mudança. */
    private Cookie loginDuring(Runnable change) {
        CompletableFuture<MockHttpServletResponse> login = transaction.execute(status -> {
            jdbc.sql("lock table spring_session in share row exclusive mode").update();
            var waitingLogin = CompletableFuture.supplyAsync(() -> {
                try {
                    return login("ana", PASSWORD);
                } catch (Exception failure) {
                    throw new IllegalStateException(failure);
                }
            });
            await().until(() -> jdbc.sql("""
                    select exists (
                        select from pg_locks where relation = 'spring_session'::regclass and not granted)""")
                    .query(Boolean.class).single());
            change.run();
            return waitingLogin;
        });

        MockHttpServletResponse response = login.join();
        assertThat(response.getStatus()).isEqualTo(204);
        return response.getCookie("session");
    }

    private int statusOf(String path, Cookie session) throws Exception {
        return mvc.perform(get(path).cookie(session)).andReturn().getResponse().getStatus();
    }
}
