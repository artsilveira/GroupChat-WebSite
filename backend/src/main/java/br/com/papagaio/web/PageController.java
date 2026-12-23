package br.com.papagaio.web;

import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class PageController {
    /** As páginas do site, uma a uma, porque cada uma terá a sua própria prévia no WhatsApp. */
    @GetMapping(path = {"/", "/entrar", "/acesso", "/pessoas"}, produces = "text/html;charset=UTF-8")
    Resource index() {
        return new ClassPathResource("static/index.html");
    }

    /** Usado pelo Render para saber se o site está no ar. Não consulta o banco, para o Neon poder dormir. */
    @GetMapping("/saude")
    String health() {
        return "ok";
    }
}
