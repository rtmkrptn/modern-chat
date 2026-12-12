package dev.rtmkrptn.modernchat.design.component;

import net.minecraft.client.gui.components.ChatComponent;

/** Master component: fine-pixel lines: a divider across a card, an edge bar down its side. */
public final class Rule {
    private Rule() {
    }

    /**
     * A horizontal divider {@code thickness} fine pixels thick, centred on GUI y {@code y},
     * from x0 to x1 (GUI pixels).
     */
    public static void horizontal(ChatComponent.ChatGraphicsAccess access, float x0, float x1, float y, int thickness, int color) {
        float f = Fine.scale();
        int px = Fine.pixel(f);
        int h = thickness * px;
        int dy = Math.round(y * f) - h / 2;
        int dx0 = Math.round(x0 * f);
        int dx1 = Math.round(x1 * f);
        Fine.inScreenPixels(access, f, () -> access.fill(dx0, dy, dx1, dy + h, color));
    }

    /**
     * A vertical bar {@code thickness} fine pixels wide at GUI x {@code x}, from y0 to y1, each
     * end pulled in by {@code insetTop}/{@code insetBottom} fine pixels (clear of rounded corners).
     */
    public static void vertical(ChatComponent.ChatGraphicsAccess access, float x, float y0, float y1,
                                int insetTop, int insetBottom, int thickness, int color) {
        float f = Fine.scale();
        int px = Fine.pixel(f);
        int top = Math.round(y0 * f) + insetTop * px;
        int bottom = Math.round(y1 * f) - insetBottom * px;
        int x0 = Math.round(x * f);
        if (bottom <= top) return;
        Fine.inScreenPixels(access, f, () -> access.fill(x0, top, x0 + thickness * px, bottom, color));
    }
}
