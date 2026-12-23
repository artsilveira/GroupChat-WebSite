package br.com.papagaio.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class PageController {
    /** Usado pelo Render para saber se o site está no ar. Não consulta o banco, para o Neon poder dormir. */
    @GetMapping("/saude")
    String health() {
        return "ok";
    }
}
