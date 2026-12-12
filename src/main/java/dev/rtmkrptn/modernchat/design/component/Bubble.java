package dev.rtmkrptn.modernchat.design.component;

import net.minecraft.client.gui.components.ChatComponent;

/**
 * Master component: a chat bubble (or a slice of one) as pixel art on the fine grid, with
 * stepped rounded corners and, optionally, a stepped concave tail at its bottom corner. A bubble
 * too small for all the corner steps gets fewer.
 */
public final class Bubble {
    private Bubble() {
    }

    /** Where the tail goes, if anywhere. */
    public enum Tail { NONE, LEFT, RIGHT }

    /**
     * @param corner how far each row from the curved edge is inset, in fine pixels
     * @param tailW  the tail's reach and {@code tailH} its height, in GUI pixels
     */
    public static void draw(ChatComponent.ChatGraphicsAccess access, int left, int y0, int right, int y1,
                            boolean roundTop, boolean roundBottom, int[] corner, Tail tail, float tailW, float tailH,
                            int color) {
        float f = Fine.scale();
        int px = Fine.pixel(f);
        int x0 = Math.round(left * f);
        int x1 = Math.round(right * f);
        int top = Math.round(y0 * f);
        int bottom = Math.round(y1 * f);
        int steps = Math.max(0, Math.min(corner.length, Math.min((x1 - x0) / (2 * px), (bottom - top) / (2 * px))));
        int rows = steps * px;
        Fine.inScreenPixels(access, f, () -> {
            int bodyTop = roundTop ? top + rows : top;
            int bodyBottom = roundBottom ? bottom - rows : bottom;
            if (bodyBottom > bodyTop) access.fill(x0, bodyTop, x1, bodyBottom, color);
            for (int i = 0; i < steps; i++) {
                int inset = corner[i] * px;
                if (roundTop) access.fill(x0 + inset, top + i * px, x1 - inset, top + (i + 1) * px, color);
                if (roundBottom) {
                    int l = tail == Tail.LEFT ? x0 : x0 + inset;
                    int r = tail == Tail.RIGHT ? x1 : x1 - inset;
                    access.fill(l, bottom - (i + 1) * px, r, bottom - i * px, color);
                }
            }
            if (tail != Tail.NONE) {
                // Flush with the bubble's bottom, sweeping out in a concave staircase.
                int tw = Math.round(tailW * f / px);
                int th = Math.round(tailH * f / px);
                for (int i = 0; i < th; i++) {
                    float t = (i + 0.5f) / th; // 0 at the bottom row, 1 at the top
                    int w = Math.round(tw * (1 - t) * (1 - t)) * px;
                    if (w <= 0) continue;
                    int y = bottom - (i + 1) * px;
                    if (tail == Tail.RIGHT) access.fill(x1, y, x1 + w, y + px, color);
                    else access.fill(x0 - w, y, x0, y + px, color);
                }
            }
        });
    }
}
