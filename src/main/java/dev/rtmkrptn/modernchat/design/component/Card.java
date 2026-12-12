package dev.rtmkrptn.modernchat.design.component;

import net.minecraft.client.gui.components.ChatComponent;

/**
 * Master component: a card (or a slice of one) as pixel art on the fine grid. Square edges,
 * corners cut in steps ({@code corner}: how far each row from the edge is inset, in fine pixels),
 * like a rounded button in a pixel-art game. A slice that doesn't start or end the card leaves
 * that edge square.
 */
public final class Card {
    private Card() {
    }

    public static void draw(ChatComponent.ChatGraphicsAccess access, int left, int y0, int right, int y1,
                            boolean roundTop, boolean roundBottom, int[] corner, int color) {
        float f = Fine.scale();
        int px = Fine.pixel(f);
        int x0 = Math.round(left * f);
        int x1 = Math.round(right * f);
        int top = Math.round(y0 * f);
        int bottom = Math.round(y1 * f);
        int rows = corner.length * px;
        Fine.inScreenPixels(access, f, () -> {
            int bodyTop = roundTop ? top + rows : top;
            int bodyBottom = roundBottom ? bottom - rows : bottom;
            if (bodyBottom > bodyTop) access.fill(x0, bodyTop, x1, bodyBottom, color);
            for (int i = 0; i < corner.length; i++) {
                int inset = corner[i] * px;
                if (roundTop) access.fill(x0 + inset, top + i * px, x1 - inset, top + (i + 1) * px, color);
                if (roundBottom) access.fill(x0 + inset, bottom - (i + 1) * px, x1 - inset, bottom - i * px, color);
            }
        });
    }
}
