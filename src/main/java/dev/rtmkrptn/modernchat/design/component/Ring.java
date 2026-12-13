package dev.rtmkrptn.modernchat.design.component;

import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Master component: a pixel-art ring or disc on the fine grid (half a GUI pixel), optionally
 * split at a share of the way round, clockwise from the top: a progress ring, a round badge.
 */
public final class Ring {
    /** Fine pixels per GUI pixel. */
    public static final int FINE = 2;
    /** One turn, as a share. */
    private static final float TURN = 1f;

    private record Pixel(int x, int y, float at) {
    }

    private record Shape(int diameter, int inset, int width) {
    }

    private static final Map<Shape, List<Pixel>> SHAPES = new HashMap<>();

    private Ring() {
    }

    /**
     * Draws a ring in the square at ({@code x}, {@code y}), {@code size} GUI pixels across:
     * {@code inset} fine pixels in from the square's edge, {@code width} fine pixels thick (0:
     * a full disc). The part up to {@code share} of the way round is {@code done}, the rest {@code rest}.
     */
    public static void draw(GuiGraphicsExtractor g, float x, float y, int size, int inset, int width, float share,
                            int done, int rest) {
        List<Pixel> pixels = SHAPES.computeIfAbsent(new Shape(size * FINE, inset, width), Ring::pixels);
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(1f / FINE, 1f / FINE);
        // Runs of neighbouring pixels of one row and one colour go in one fill.
        int runX = 0, runY = 0, runEnd = 0, runColor = 0;
        boolean open = false;
        for (Pixel p : pixels) {
            int color = p.at() <= share ? done : rest;
            if (open && p.y() == runY && p.x() == runEnd && color == runColor) {
                runEnd++;
                continue;
            }
            if (open) g.fill(runX, runY, runEnd, runY + 1, runColor);
            runX = p.x();
            runY = p.y();
            runEnd = p.x() + 1;
            runColor = color;
            open = true;
        }
        if (open) g.fill(runX, runY, runEnd, runY + 1, runColor);
        g.pose().popMatrix();
    }

    /** A disc of one colour. */
    public static void disc(GuiGraphicsExtractor g, float x, float y, int size, int color) {
        draw(g, x, y, size, 0, 0, TURN, color, color);
    }

    /** The ring's pixels, row by row, each with where on the ring it is (0 at the top, clockwise). */
    private static List<Pixel> pixels(Shape shape) {
        List<Pixel> out = new ArrayList<>();
        float c = shape.diameter() / 2f;
        float outer = c - shape.inset();
        float inner = shape.width() == 0 ? 0 : outer - shape.width();
        for (int y = 0; y < shape.diameter(); y++) {
            for (int x = 0; x < shape.diameter(); x++) {
                float dx = x + 0.5f - c, dy = y + 0.5f - c;
                float d = (float) Math.hypot(dx, dy);
                if (d > outer || d < inner) continue;
                float at = (float) (Math.atan2(dx, -dy) / (2 * Math.PI));
                out.add(new Pixel(x, y, at < 0 ? at + TURN : at));
            }
        }
        return out;
    }
}
