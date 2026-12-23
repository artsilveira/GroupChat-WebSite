package br.com.papagaio.security;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
class CsrfController {
    /** O site chama esta rota antes de enviar dados. O Spring Security responde com o cookie XSRF-TOKEN. */
    @GetMapping("/api/csrf")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void csrf() {}
}
