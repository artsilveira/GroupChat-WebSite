package br.com.papagaio.member;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;

/**
 * Limita os erros de senha por endereço de rede. Não conta por usuário, porque qualquer um bloquearia a conta dos
 * outros. É uma proteção básica contra abuso, e não contra ataques distribuídos: cada endereço ganha os seus palpites.
 * Fica na memória, porque um ataque gravado no banco o manteria acordado até acabar o plano grátis.
 */
public class LoginAttempts {
    private static final int MAX_ATTEMPTS = 10;
    private static final Duration WINDOW = Duration.ofMinutes(15);
    private static final int MAX_ADDRESSES = 10_000;

    private record Count(Instant since, int attempts) {}

    private final Clock clock;
    /** Do endereço mais antigo para o mais novo, porque mudar um valor não muda a posição dele. */
    private final LinkedHashMap<String, Count> counts = new LinkedHashMap<>();

    public LoginAttempts(Clock clock) {
        this.clock = clock;
    }

    /** Conta a tentativa e devolve se ela é permitida. */
    public synchronized boolean register(String address) {
        Instant now = clock.instant();
        forgetExpired(now);

        Count count = counts.getOrDefault(address, new Count(now, 0));
        if (count.attempts() >= MAX_ATTEMPTS) {
            return false;
        }
        counts.put(address, new Count(count.since(), count.attempts() + 1));
        if (counts.size() > MAX_ADDRESSES) {
            // Esquece até quem está bloqueado. Recusar endereços novos impediria todo mundo de entrar.
            counts.pollFirstEntry();
        }
        return true;
    }

    /** Desconta uma tentativa que não foi um erro de senha. */
    public synchronized void undo(String address) {
        counts.computeIfPresent(address, (key, count) ->
                count.attempts() == 1 ? null : new Count(count.since(), count.attempts() - 1));
    }

    public synchronized void clear(String address) {
        counts.remove(address);
    }

    private void forgetExpired(Instant now) {
        var oldestFirst = counts.values().iterator();
        while (oldestFirst.hasNext() && !oldestFirst.next().since().plus(WINDOW).isAfter(now)) {
            oldestFirst.remove();
        }
    }
}
