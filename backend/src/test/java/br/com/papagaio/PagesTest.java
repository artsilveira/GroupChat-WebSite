package br.com.papagaio;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PagesTest extends IntegrationTest {
    @Test
    void healthAnswersWithoutLogin() throws Exception {
        mvc.perform(get("/saude")).andExpect(status().isOk()).andExpect(content().string("ok"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/", "/entrar", "/acesso", "/pessoas"})
    void sitePagesOpenWithoutLogin(String path) throws Exception {
        mvc.perform(get(path))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/html"))
                .andExpect(content().string(containsString("página de teste")))
                .andExpect(header().string("X-Robots-Tag", "noindex, nofollow"))
                .andExpect(header().string("Cache-Control", containsString("no-store")))
                .andExpect(header().string("Referrer-Policy", "no-referrer"))
                .andExpect(header().string("Content-Security-Policy", "default-src 'self'"));
    }

    /** O nome de cada arquivo muda junto com o conteúdo, então a cópia guardada nunca fica velha. */
    @Test
    void assetsAreCachedForAYear() throws Exception {
        mvc.perform(get("/assets/teste.js"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "max-age=31536000"));
        mvc.perform(get("/assets/versao-antiga.js"))
                .andExpect(status().isNotFound())
                .andExpect(header().string("Cache-Control", containsString("no-store")));
    }

    @Test
    void unknownPageIsNotFound() throws Exception {
        mvc.perform(get("/nao-existe"))
                .andExpect(status().isNotFound())
                .andExpect(header().string("X-Robots-Tag", "noindex, nofollow"));
    }

    @Test
    void unknownApiRouteRequiresLogin() throws Exception {
        mvc.perform(get("/api/nao-existe"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("X-Robots-Tag", "noindex, nofollow"));
    }
}
