package dev.rtmkrptn.modernchat.render;

import dev.rtmkrptn.modernchat.media.MediaRef;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.FormattedCharSink;

/**
 * An empty chat line that reserves vertical room for one band of an inline image.
 *
 * <p>Chat lines all share one height, so an image {@code n} lines tall is represented by
 * {@code n} spacer lines appended to its message. Each spacer knows which band of the image it
 * carries, and the line hook draws exactly that band. Scrolling, fading and clipping at the top
 * of the chat box then come from vanilla's own line walk for free.
 *
 * <p>It contains no characters, so it has zero text width and nothing to narrate or copy.
 * {@code link} is the style a click on the picture acts on: the link it came from. A web page's
 * preview card ({@code card}, see {@link LinkCard}) is cut into bands the same way;
 * {@code maxWidth} is the room it was laid out in.
 */
public record MediaSpacer(MediaRef ref, int band, int x, int drawWidth, int drawHeight, Style link, boolean card, int maxWidth)
        implements FormattedCharSequence {
    @Override
    public boolean accept(FormattedCharSink sink) {
        return true;
    }
}
