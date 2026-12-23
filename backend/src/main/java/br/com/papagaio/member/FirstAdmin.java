package br.com.papagaio.member;

import java.nio.charset.StandardCharsets;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** Cria a conta do administrador ao iniciar, enquanto não houver nenhum membro. */
@Component
class FirstAdmin implements ApplicationRunner {
    private static final int MIN_CHARACTERS = 12;
    /** Limite do BCrypt. */
    private static final int MAX_BYTES = 72;

    private final MemberRepository members;
    private final PasswordEncoder passwordEncoder;
    private final TransactionTemplate transaction;
    private final String username;
    private final String password;

    FirstAdmin(
            MemberRepository members,
            PasswordEncoder passwordEncoder,
            TransactionTemplate transaction,
            @Value("${ADMIN_USERNAME:}") String username,
            @Value("${ADMIN_PASSWORD:}") String password) {
        this.members = members;
        this.passwordEncoder = passwordEncoder;
        this.transaction = transaction;
        this.username = username.strip();
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (username.isEmpty() || password.isEmpty() || !members.isEmpty()) {
            return;
        }
        requireValidPassword();

        // O hash é demorado, então fica fora da transação, para o bloqueio durar pouco.
        String passwordHash = passwordEncoder.encode(password);
        transaction.executeWithoutResult(status -> createIfStillEmpty(passwordHash));
    }

    /** O Render pode ligar a versão nova antes de desligar a antiga, então a verificação se repete com a tabela bloqueada. */
    private void createIfStillEmpty(String passwordHash) {
        members.lockForWriting();
        if (members.isEmpty()) {
            members.create(members.findOnlyGroupId(), username, username, passwordHash, true);
        }
    }

    /** A mensagem vai para os registros, então nunca inclui o valor. */
    private void requireValidPassword() {
        if (password.length() < MIN_CHARACTERS
                || password.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            throw new IllegalStateException("ADMIN_PASSWORD precisa ter pelo menos " + MIN_CHARACTERS
                    + " caracteres e no máximo " + MAX_BYTES + " bytes.");
        }
    }
}
