package br.com.papagaio.member;

import br.com.papagaio.member.AccessLinkRepository.Recipient;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

/** Links secretos de uso único, para criar uma conta ou uma senha nova. */
@Service
class AccessLinkService {
    private static final int TOKEN_BYTES = 32;
    private static final Pattern USERNAME = Pattern.compile("[A-Za-z0-9._-]{2,30}");

    private final AccessLinkRepository links;
    private final MemberRepository members;
    private final PasswordEncoder passwordEncoder;
    private final TransactionTemplate transaction;
    private final LoginAttempts loginAttempts;
    private final SecureRandom random = new SecureRandom();

    AccessLinkService(
            AccessLinkRepository links,
            MemberRepository members,
            PasswordEncoder passwordEncoder,
            TransactionTemplate transaction,
            LoginAttempts loginAttempts) {
        this.links = links;
        this.members = members;
        this.passwordEncoder = passwordEncoder;
        this.transaction = transaction;
        this.loginAttempts = loginAttempts;
    }

    /** Devolve o código do link. É a única vez que ele existe fora do link: o banco guarda só o hash. */
    String invite(UUID groupId, String name) {
        String token = newToken();
        links.createInvite(groupId, name, hash(token));
        return token;
    }

    String newPassword(Member member) {
        String token = newToken();
        links.replaceNewPasswordLink(member.groupId(), member.id(), hash(token));
        return token;
    }

    Recipient check(String token) {
        return links.findRecipient(hash(token)).orElseThrow(AccessLinkService::invalidLink);
    }

    /** Cria a conta do convidado, ou troca a senha de quem já é membro. */
    void use(String token, String username, String password) {
        // Antes do hash da senha, que é demorado e não pode ser gasto com links inventados.
        Recipient recipient = check(token);
        boolean invite = recipient.username() == null;
        String newUsername = username.strip();
        if (!PasswordRule.accepts(password) || (invite && !USERNAME.matcher(newUsername).matches())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }

        String passwordHash = passwordEncoder.encode(password);
        try {
            transaction.executeWithoutResult(status -> spend(hash(token), newUsername, passwordHash));
        } catch (DuplicateKeyException usernameTaken) {
            // A transação foi desfeita, então o link continua valendo.
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
        // Quem esqueceu a senha pode ter errado até ser bloqueado.
        loginAttempts.clear(invite ? newUsername : recipient.username());
    }

    private void spend(String tokenHash, String username, String passwordHash) {
        AccessLink link = links.take(tokenHash).orElseThrow(AccessLinkService::invalidLink);
        if (link.memberId() == null) {
            members.create(link.groupId(), username, link.invitedName(), passwordHash, false);
        } else {
            members.changePassword(link.memberId(), passwordHash);
            members.endSessions(link.memberId());
        }
    }

    private static ResponseStatusException invalidLink() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    private String newToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        random.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

    /** O mesmo cálculo de docs/recuperar-administrador.sql. */
    private static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }
}
