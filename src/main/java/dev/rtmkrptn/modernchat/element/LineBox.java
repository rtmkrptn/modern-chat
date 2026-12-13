package dev.rtmkrptn.modernchat.element;

import org.jspecify.annotations.Nullable;

/**
 * One line of a message, for what goes on it (head, time).
 *
 * @param textY      the y the game draws the line's text at
 * @param boxBottom  the bottom of the line's box
 * @param lineHeight a line box's height
 * @param lineX      where the line's x=0 is, chat-local
 * @param first      the message's first line
 * @param last       the message's last line
 * @param media      the picture this line holds a band of, if any
 * @param alpha      how visible, 0 to 1
 */
public record LineBox(int textY, int boxBottom, int lineHeight, int lineX, boolean first, boolean last,
                      @Nullable MediaBox media, float alpha) {
    /**
     * A band of a picture.
     *
     * @param x      its left, from the text start
     * @param width  its drawn size
     * @param band   which band of it this line holds, from the top
     */
    public record MediaBox(int x, int width, int height, int band) {
    }
}
