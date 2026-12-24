package br.com.papagaio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.util.HtmlUtils;

class PagesTest extends IntegrationTest {
    @Test
    void healthAnswersWithoutLogin() throws Exception {
        mvc.perform(get("/saude")).andExpect(status().isOk()).andExpect(content().string("ok"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "/", "/entrar", "/acesso", "/pessoas", "/historia", "/criar", "/frases/nova",
        "/frases/0b5a0f0e-3f43-4c7e-9d0b-6a1f8f0c2d11",
        "/enquetes/nova",
        "/enquetes/0b5a0f0e-3f43-4c7e-9d0b-6a1f8f0c2d11",
        "/enquetes/0b5a0f0e-3f43-4c7e-9d0b-6a1f8f0c2d11/editar",
    })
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

    @Test
    void pollPageHasTheQuestionInThePreview() throws Exception {
        UUID poll = insertPoll("Quem leva o carvão? 🔥");

        assertThat(previewOf(open(get("/enquetes/" + poll)))).containsExactly(
                Map.entry("og:title", "Quem leva o carvão? 🔥"),
                Map.entry("og:description", "Enquete no Papagaio"),
                Map.entry("og:url", "https://oficial.test/enquetes/" + poll));
    }

    /** Quem visita pode escrever o que quiser nestes cabeçalhos. */
    @Test
    void previewIgnoresTheAddressInTheRequest() throws Exception {
        UUID poll = insertPoll("Quem leva o carvão?");

        String html = open(get("/enquetes/" + poll)
                .header("Host", "falso.test")
                .header("X-Forwarded-Host", "falso.test")
                .header("X-Forwarded-Proto", "http")
                .header("X-Forwarded-Prefix", "/falso.test")
                .header("Forwarded", "host=falso.test;proto=http")
                .with(request -> {
                    request.setServerName("falso.test");
                    return request;
                }));

        assertThat(previewOf(html)).contains(Map.entry("og:url", "https://oficial.test/enquetes/" + poll));
        assertThat(html).doesNotContain("falso.test");
    }

    @Test
    void previewShowsNothingElse() throws Exception {
        UUID poll = insertPoll("Quem leva o carvão?");

        assertThat(open(get("/enquetes/" + poll))).doesNotContain("Duna", "Davi", "davi");
    }

    @Test
    void questionNeverBecomesCode() throws Exception {
        String question = "\"><script>alert(1)</script> 'pão' & café";
        UUID poll = insertPoll(question);

        String html = open(get("/enquetes/" + poll));

        assertThat(html).doesNotContain("<script>").contains("&lt;script&gt;");
        assertThat(previewOf(html)).contains(Map.entry("og:title", question));
    }

    @Test
    void whoSaidPreviewNeverShowsTheQuote() throws Exception {
        UUID poll = insertPoll("Quem disse isso?");
        jdbc.sql("""
                with quote as (
                    insert into quotes (group_id, said_by, kept_by, text, context, said_on)
                    select group_id, id, id, 'Chego em dez minutos', 'No portão', '2019-03-09' from members
                    returning id
                )
                update polls set kind = 'WHO_SAID', quote_id = quote.id from quote""").update();

        String whileOpen = open(get("/enquetes/" + poll));
        jdbc.sql("update polls set closes_at = now()").update();

        assertThat(open(get("/enquetes/" + poll))).isEqualTo(whileOpen)
                .doesNotContain("Chego", "portão", "2019", "Davi", "davi");
        assertThat(previewOf(whileOpen)).containsExactly(
                Map.entry("og:title", "Quem disse isso?"),
                Map.entry("og:description", "Enquete no Papagaio"),
                Map.entry("og:url", "https://oficial.test/enquetes/" + poll));
    }

    /** A prévia é a mesma para qualquer endereço, então não confirma se a frase existe. */
    @Test
    void quotePreviewIsAlwaysTheSame() throws Exception {
        UUID kept = jdbc.sql("""
                insert into quotes (group_id, said_by, kept_by, text, said_on)
                select group_id, id, id, 'Chego em dez minutos', '2019-03-09' from members where id = :author
                returning id""")
                .param("author", insertMember("Davi")).query(UUID.class).single();
        UUID invented = UUID.randomUUID();

        String html = open(get("/frases/" + kept));

        assertThat(html).isEqualTo(open(get("/frases/" + invented)).replace(invented.toString(), kept.toString()));
        assertThat(previewOf(html)).containsExactly(
                Map.entry("og:title", "Uma frase no Papagaio"),
                Map.entry("og:description", "Entre para ler."),
                Map.entry("og:url", "https://oficial.test/frases/" + kept));
    }

    @Test
    void brokenQuoteLinkOpensTheCommonPage() throws Exception {
        assertThat(open(get("/frases/0b5a0f0e-3f43"))).isEqualTo(open(get("/")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0b5a0f0e-3f43-4c7e-9d0b-6a1f8f0c2d11", "0b5a0f0e-3f43", "outra-coisa"})
    void unknownPollOpensTheCommonPage(String id) throws Exception {
        assertThat(open(get("/enquetes/" + id))).isEqualTo(open(get("/")));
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

    /** Uma enquete do Davi, com a opção "Duna". */
    private UUID insertPoll(String question) {
        return jdbc.sql("""
                with poll as (
                    insert into polls (group_id, author_id, kind, question)
                    select group_id, id, 'COMMON', :question from members where id = :author returning id
                ), option as (
                    insert into poll_options (poll_id, position, label) select id, 0, 'Duna' from poll
                )
                select id from poll""")
                .param("question", question).param("author", insertMember("Davi"))
                .query(UUID.class).single();
    }

    private String open(MockHttpServletRequestBuilder page) throws Exception {
        return mvc.perform(page).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    /** As marcas que o WhatsApp lê, dentro do head. */
    private static List<Map.Entry<String, String>> previewOf(String html) {
        String head = html.substring(html.indexOf("<head>"), html.indexOf("</head>"));
        return Pattern.compile("<meta property=\"([^\"]*)\" content=\"([^\"]*)\" />").matcher(head).results()
                .map(tag -> Map.entry(tag.group(1), HtmlUtils.htmlUnescape(tag.group(2)))).toList();
    }
}
