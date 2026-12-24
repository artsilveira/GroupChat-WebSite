package br.com.papagaio.web;

import br.com.papagaio.poll.PollRepository;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.HtmlUtils;

@RestController
class PageController {
    private static final String HTML = "text/html;charset=UTF-8";
    private static final Resource INDEX = new ClassPathResource("static/index.html");

    private final PollRepository polls;
    private final String publicUrl;

    PageController(PollRepository polls, @Value("${papagaio.public-url}") String publicUrl) {
        this.polls = polls;
        this.publicUrl = publicUrl;
    }

    /** As páginas do site, uma a uma, porque algumas têm a sua própria prévia no WhatsApp. */
    @GetMapping(
            path = {
                "/", "/entrar", "/acesso", "/pessoas", "/historia", "/criar", "/frases/nova", "/enquetes/nova",
                "/enquetes/{id}/editar"
            },
            produces = HTML)
    Resource index() {
        return INDEX;
    }

    /** O WhatsApp lê este HTML sem login e sem executar o site, então ele só pode trazer a pergunta. */
    @GetMapping(path = "/enquetes/{id}", produces = HTML)
    String poll(@PathVariable String id) throws IOException {
        return withPreview(parse(id).flatMap(poll -> polls.findQuestion(poll)
                .map(question -> preview(question, "Enquete no Papagaio", "/enquetes/" + poll))));
    }

    /** Igual para qualquer frase, sem consultar o banco: a prévia não mostra a frase nem confirma que ela existe. */
    @GetMapping(path = "/frases/{id}", produces = HTML)
    String quote(@PathVariable String id) throws IOException {
        return withPreview(parse(id)
                .map(quote -> preview("Uma frase no Papagaio", "Entre para ler.", "/frases/" + quote)));
    }

    /** Usado pelo Render para saber se o site está no ar. Não consulta o banco, para o Neon poder dormir. */
    @GetMapping("/saude")
    String health() {
        return "ok";
    }

    private static String withPreview(Optional<String> preview) throws IOException {
        return INDEX.getContentAsString(StandardCharsets.UTF_8)
                .replace("</head>", preview.orElse("") + "</head>");
    }

    /** O endereço vem da configuração: o do pedido é o que o visitante quiser escrever. */
    private String preview(String title, String description, String path) {
        return """
                <meta property="og:title" content="%s" />
                <meta property="og:description" content="%s" />
                <meta property="og:url" content="%s%s" />
                """.formatted(HtmlUtils.htmlEscape(title, "UTF-8"), description, publicUrl, path);
    }

    /** Um link pode chegar cortado. A página abre, e a tela avisa que não há nada ali. */
    private static Optional<UUID> parse(String id) {
        try {
            return Optional.of(UUID.fromString(id));
        } catch (IllegalArgumentException invalid) {
            return Optional.empty();
        }
    }
}
