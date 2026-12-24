package br.com.papagaio;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/** O dia do grupo. O servidor roda em UTC, onde uma frase das 22h já cairia no dia seguinte. */
public final class GroupTime {
    private static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");

    private GroupTime() {}

    public static LocalDate dayOf(Instant moment) {
        return moment.atZone(ZONE).toLocalDate();
    }
}
