package dev.rtmkrptn.modernchat.element;

/**
 * A message's text as laid out, in chat-local pixels from its text start.
 *
 * @param firstLineWidth its first line
 * @param widest         its widest line or picture
 * @param contentWidth   what its surface must hold: the widest line, and room for its time
 */
public record Shape(int firstLineWidth, int widest, int contentWidth) {
}
