package br.com.papagaio.security;

import br.com.papagaio.member.Member;
import java.util.List;
import org.springframework.security.core.userdetails.User;

/** Quem entrou, como fica guardado na sessão: só o id e a versão da senha usada. O resto vem do banco. */
class SessionMember extends User {
    private final int passwordVersion;

    SessionMember(Member member) {
        super(member.id().toString(), member.passwordHash(), List.of());
        this.passwordVersion = member.passwordVersion();
    }

    int passwordVersion() {
        return passwordVersion;
    }
}
