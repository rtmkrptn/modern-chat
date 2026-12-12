package dev.rtmkrptn.modernchat.design.component;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Master component: popup panels (the hover preview). */
public final class Panel {
    private Panel() {
    }

    /** Vanilla's tooltip box: near-black with a purple gradient border, opaque. */
    public static void tooltip(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1) {
        int bg = 0xFF100010; // opaque: chat text must not show through the picture
        g.fill(x0, y0 - 1, x1, y0, bg);
        g.fill(x0, y1, x1, y1 + 1, bg);
        g.fill(x0, y0, x1, y1, bg);
        g.fill(x0 - 1, y0, x0, y1, bg);
        g.fill(x1, y0, x1 + 1, y1, bg);
        g.fillGradient(x0, y0 + 1, x0 + 1, y1 - 1, 0x505000FF, 0x5028007F);
        g.fillGradient(x1 - 1, y0 + 1, x1, y1 - 1, 0x505000FF, 0x5028007F);
        g.fill(x0, y0, x1, y0 + 1, 0x505000FF);
        g.fill(x0, y1 - 1, x1, y1, 0x5028007F);
    }

    /**
     * A panel with stepped corners on the fine grid. {@code inset} fine pixels are trimmed off
     * every side, with each corner step one smaller, so an inset panel over a plain one leaves a border.
     */
    public static void pixel(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int[] corner, int color, int inset) {
        float f = (float) Math.max(1, Minecraft.getInstance().getWindow().getGuiScale());
        int px = Fine.pixel(f);
        int l = Math.round(x0 * f) + inset * px, r = Math.round(x1 * f) - inset * px;
        int t = Math.round(y0 * f) + inset * px, b = Math.round(y1 * f) - inset * px;
        int steps = 0;
        int[] c = new int[corner.length];
        for (int i = 0; i < corner.length; i++) {
            c[i] = Math.max(0, corner[i] - inset);
            if (c[i] > 0) steps = i + 1;
        }
        g.pose().pushMatrix();
        g.pose().scale(1 / f, 1 / f);
        try {
            g.fill(l, t + steps * px, r, b - steps * px, color);
            for (int i = 0; i < steps; i++) {
                int in = c[i] * px;
                g.fill(l + in, t + i * px, r - in, t + (i + 1) * px, color);
                g.fill(l + in, b - (i + 1) * px, r - in, b - i * px, color);
            }
        } finally {
            g.pose().popMatrix();
        }
    }
}
