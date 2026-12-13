package dev.rtmkrptn.modernchat.design.component;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.ARGB;

/** Master component: a message's time, plain or on a dark pill (over a picture). */
public final class TimeLabel {
    private TimeLabel() {
    }

    public static void plain(GuiGraphicsExtractor g, Font font, String time, int x, int y, int rgb, float alpha) {
        g.text(font, time, x, y, ARGB.color(Math.round(alpha * 255), rgb), false);
    }

    /**
     * On a pill reaching {@code padX} left and right of the text and {@code padTop} above it, its
     * corners as {@code corner} (see Corners); {@code pillAlpha} is the pill's opacity, 0 to 255.
     */
    public static void pill(GuiGraphicsExtractor g, Font font, String time, int x, int y, int padX, int padTop,
                            int[] corner, int pillRgb, int pillAlpha, int rgb, float alpha) {
        int w = font.width(time);
        Rounded.fill(g, x - padX, y - padTop, w + 2 * padX, font.lineHeight + padTop, corner,
                ARGB.color(Math.round(alpha * pillAlpha), pillRgb));
        plain(g, font, time, x, y, rgb, alpha);
    }
}
