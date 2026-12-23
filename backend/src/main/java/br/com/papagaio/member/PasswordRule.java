package br.com.papagaio.member;

import java.nio.charset.StandardCharsets;

/** A mesma regra para todas as senhas do site. Só o tamanho importa: uma frase simples é aceita. */
final class PasswordRule {
    static final int MIN_CHARACTERS = 12;
    /** Limite do BCrypt. */
    static final int MAX_BYTES = 72;

    private PasswordRule() {}

    static boolean accepts(String password) {
        return password.length() >= MIN_CHARACTERS
                && password.getBytes(StandardCharsets.UTF_8).length <= MAX_BYTES;
    }
}
