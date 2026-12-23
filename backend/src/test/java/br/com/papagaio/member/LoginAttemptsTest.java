package br.com.papagaio.member;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class LoginAttemptsTest {
    private final TestClock clock = new TestClock();
    private final LoginAttempts attempts = new LoginAttempts(clock);

    @Test
    void eleventhAttemptIsRefused() {
        assertThat(allowedOf(11, "casa")).isEqualTo(10);
    }

    @Test
    void countRestartsAfter15Minutes() {
        attempts.register("casa");
        clock.advance(Duration.ofMinutes(14));
        allowedOf(10, "casa");
        assertThat(attempts.register("casa")).isFalse();

        clock.advance(Duration.ofMinutes(1));

        assertThat(allowedOf(11, "casa")).isEqualTo(10);
    }

    @Test
    void insistingForHoursBlocksOnlyWhoInsists() {
        for (int window = 0; window < 8; window++) {
            assertThat(allowedOf(50, "estranho")).isEqualTo(10);
            assertThat(attempts.register("casa")).isTrue();
            clock.advance(Duration.ofMinutes(15));
        }
    }

    @Test
    void undoneAttemptDoesNotCount() {
        allowedOf(9, "casa");

        attempts.register("casa");
        attempts.undo("casa");

        assertThat(allowedOf(2, "casa")).isOne();
    }

    /** A limitação conhecida: com muitos endereços, dá para fazer a tabela esquecer quem estava bloqueado. */
    @Test
    void fullTableForgetsTheOldestAndRefusesNobody() {
        allowedOf(10, "mais antigo");
        clock.advance(Duration.ofMinutes(1));
        allowedOf(10, "segundo");

        for (int i = 0; i < 9_999; i++) {
            assertThat(attempts.register("endereço" + i)).isTrue();
        }

        assertThat(attempts.register("segundo")).isFalse();
        assertThat(attempts.register("mais antigo")).isTrue();
    }

    private int allowedOf(int count, String address) {
        int allowed = 0;
        for (int i = 0; i < count; i++) {
            if (attempts.register(address)) {
                allowed++;
            }
        }
        return allowed;
    }

    private static class TestClock extends Clock {
        private Instant now = Instant.parse("2026-01-01T00:00:00Z");

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            throw new UnsupportedOperationException();
        }
    }
}
