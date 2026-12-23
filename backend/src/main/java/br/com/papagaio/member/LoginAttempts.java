package br.com.papagaio.member;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Limita os palpites de senha por nome de usuário. Fica na memória, porque um ataque gravado no banco o manteria
 * acordado até acabar o plano grátis.
 */
public class LoginAttempts {
    private static final int MAX_ATTEMPTS = 5;
    private static final Duration WINDOW = Duration.ofMinutes(15);
    private static final int MAX_NAMES = 10_000;
    /** O maior usuário aceito em um convite. Nomes maiores são cortados, para a tabela cheia ocupar pouco. */
    private static final int MAX_NAME_LENGTH = 30;

    private record Count(Instant since, int attempts) {}

    private final Clock clock;
    /** Do nome mais antigo para o mais novo, porque mudar um valor não muda a posição dele. */
    private final Map<String, Count> counts = new LinkedHashMap<>();

    public LoginAttempts(Clock clock) {
        this.clock = clock;
    }

    /** Conta a tentativa e devolve se ela é permitida. */
    public synchronized boolean register(String username) {
        Instant now = clock.instant();
        forgetExpired(now);

        String name = key(username);
        Count count = counts.getOrDefault(name, new Count(now, 0));
        // Com a tabela cheia, esquecer um nome antigo permitiria liberar alguém bloqueado enchendo a tabela.
        boolean noRoom = counts.size() >= MAX_NAMES && !counts.containsKey(name);
        if (noRoom || count.attempts() >= MAX_ATTEMPTS) {
            return false;
        }
        counts.put(name, new Count(count.since(), count.attempts() + 1));
        return true;
    }

    /** Desconta uma tentativa que não chegou a conferir a senha. */
    public synchronized void undo(String username) {
        counts.computeIfPresent(key(username), (name, count) ->
                count.attempts() == 1 ? null : new Count(count.since(), count.attempts() - 1));
    }

    public synchronized void clear(String username) {
        counts.remove(key(username));
    }

    private void forgetExpired(Instant now) {
        var oldestFirst = counts.values().iterator();
        while (oldestFirst.hasNext() && !oldestFirst.next().since().plus(WINDOW).isAfter(now)) {
            oldestFirst.remove();
        }
    }

    private static String key(String username) {
        String name = MemberRepository.normalize(username);
        return name.length() > MAX_NAME_LENGTH ? name.substring(0, MAX_NAME_LENGTH) : name;
    }
}
