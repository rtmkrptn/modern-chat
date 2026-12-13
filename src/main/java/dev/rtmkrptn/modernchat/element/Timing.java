package dev.rtmkrptn.modernchat.element;

import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * When a message arrived.
 *
 * @param receivedMs  when it arrived, epoch milliseconds
 * @param runStartMs  when its run started
 * @param sameAsAbove the message above in its run shows the same time
 */
public record Timing(long receivedMs, long runStartMs, boolean sameAsAbove) {
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");

    /** Its time, as shown. */
    public String time() {
        return format(receivedMs);
    }

    /** When its run started, as shown. */
    public String runTime() {
        return format(runStartMs);
    }

    public static String format(long ms) {
        return LocalTime.ofInstant(Instant.ofEpochMilli(ms), ZoneId.systemDefault()).format(CLOCK);
    }
}
