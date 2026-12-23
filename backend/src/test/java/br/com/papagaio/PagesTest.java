package br.com.papagaio;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

class PagesTest extends IntegrationTest {
    @Test
    void healthAnswersWithoutLogin() throws Exception {
        mvc.perform(get("/saude")).andExpect(status().isOk()).andExpect(content().string("ok"));
    }
}
