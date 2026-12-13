package dev.rtmkrptn.modernchat.design.component;

import dev.rtmkrptn.modernchat.element.Picture;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Master component: a rectangle with stepped round corners, as pixel art on the fine grid (the
 * same corners as a bubble's), filled with a colour or showing a picture. One too small for all
 * the corner steps gets fewer.
 */
public final class Rounded {
    /**
     * Texture coordinates are whole numbers of this many parts of a texture pixel, so a strip of
     * a corner maps to its exact part of the picture.
     */
    private static final int TEXEL_PARTS = 64;

    private Rounded() {
    }

    /** @param corner how far each row from the edge is inset, in fine pixels (see Corners) */
    public static void fill(GuiGraphicsExtractor g, float x, float y, int w, int h, int[] corner, int color) {
        draw(g, x, y, w, h, corner, (x0, y0, x1, y1, fw, fh) -> g.fill(x0, y0, x1, y1, color));
    }

    /** The picture, stretched to {@code w} by {@code h}, its corners cut round. */
    public static void picture(GuiGraphicsExtractor g, Picture picture, float x, float y, int w, int h, int[] corner,
                               int color) {
        draw(g, x, y, w, h, corner, (x0, y0, x1, y1, fw, fh) -> {
            float u = (picture.u() + picture.width() * (x0 / (float) fw)) * TEXEL_PARTS;
            float v = (picture.v() + picture.height() * (y0 / (float) fh)) * TEXEL_PARTS;
            int uWidth = Math.round(picture.width() * ((x1 - x0) / (float) fw) * TEXEL_PARTS);
            int vHeight = Math.round(picture.height() * ((y1 - y0) / (float) fh) * TEXEL_PARTS);
            g.blit(dev.rtmkrptn.modernchat.compat.Mc.GUI_TEXTURED, picture.texture(), x0, y0, u, v, x1 - x0, y1 - y0,
                    uWidth, vHeight, picture.textureWidth() * TEXEL_PARTS, picture.textureHeight() * TEXEL_PARTS, color);
        });
    }

    /** One rectangle of the shape, in fine pixels from its top left; {@code fw} by {@code fh} is the whole. */
    private interface Part {
        void draw(int x0, int y0, int x1, int y1, int fw, int fh);
    }

    private static void draw(GuiGraphicsExtractor g, float x, float y, int w, int h, int[] corner, Part part) {
        int fw = w * Ring.FINE, fh = h * Ring.FINE;
        if (fw <= 0 || fh <= 0) return;
        int steps = Math.max(0, Math.min(corner.length, Math.min(fw / 2, fh / 2)));
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(1f / Ring.FINE, 1f / Ring.FINE);
        part.draw(0, steps, fw, fh - steps, fw, fh);
        for (int i = 0; i < steps; i++) {
            int inset = corner[i];
            part.draw(inset, i, fw - inset, i + 1, fw, fh);
            part.draw(inset, fh - 1 - i, fw - inset, fh - i, fw, fh);
        }
        g.pose().popMatrix();
    }
}
