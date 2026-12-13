package dev.rtmkrptn.modernchat.element;

/**
 * Where to draw what goes behind a message, or behind some of its lines. Chat-local, with x=0 at
 * the line's own start ({@code lineX} from the text start).
 *
 * @param top           top of the first line box covered
 * @param bottom        bottom of the last line box covered
 * @param chatWidth     the chat area's width
 * @param lineX         where the line's x=0 is, chat-local
 * @param first         this reaches the message's first line
 * @param last          this reaches the message's last line
 * @param fallbackWidth its text width, when the message has not been laid out
 * @param aboveShown    the message above still shows (a card continued from it has no top of its own if so)
 * @param alpha         how visible, 0 to 1
 */
public record SurfaceBox(int top, int bottom, int chatWidth, int lineX, boolean first, boolean last,
                         int fallbackWidth, boolean aboveShown, float alpha) {
}
