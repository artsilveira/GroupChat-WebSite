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
    void sixthAttemptIsRefused() {
        assertThat(allowedOf(6, "arthur")).isEqualTo(5);
    }

    @Test
    void countRestartsAfter15Minutes() {
        attempts.register("arthur");
        clock.advance(Duration.ofMinutes(14));
        allowedOf(5, "arthur");
        assertThat(attempts.register("arthur")).isFalse();

        clock.advance(Duration.ofMinutes(1));

        assertThat(allowedOf(6, "arthur")).isEqualTo(5);
    }

    @Test
    void nameVariationsCountTogether() {
        allowedOf(3, " Arthur");
        assertThat(allowedOf(3, "ARTHUR")).isEqualTo(2);

        String longName = "a".repeat(30);
        allowedOf(3, longName + "b");
        assertThat(allowedOf(3, longName + "c")).isEqualTo(2);
    }

    @Test
    void undoneAttemptDoesNotCount() {
        allowedOf(4, "arthur");

        attempts.register("arthur");
        attempts.undo("arthur");

        assertThat(allowedOf(2, "arthur")).isOne();
    }

    @Test
    void floodingWithNamesGivesNoExtraGuesses() {
        allowedOf(5, "arthur");

        fillTable();

        assertThat(attempts.register("arthur")).isFalse();
    }

    @Test
    void fullTableRefusesOnlyNewNames() {
        allowedOf(2, "arthur");

        fillTable();

        assertThat(attempts.register("ana")).isFalse();
        assertThat(allowedOf(5, "arthur")).isEqualTo(3);
    }

    @Test
    void fullTableOpensAgain() {
        fillTable();

        clock.advance(Duration.ofMinutes(15));

        assertThat(attempts.register("ana")).isTrue();
    }

    private void fillTable() {
        for (int i = 0; i < 10_000; i++) {
            attempts.register("nome" + i);
        }
    }

    private int allowedOf(int count, String username) {
        int allowed = 0;
        for (int i = 0; i < count; i++) {
            if (attempts.register(username)) {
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
