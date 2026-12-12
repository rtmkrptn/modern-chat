package dev.rtmkrptn.modernchat.chat;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

import java.util.EnumMap;
import java.util.Map;

/**
 * The chat toolbar's icons: solid pixel-art glyphs on a 16x16 grid, drawn at 8x8 GUI pixels, so
 * their pixels are half the game's, like the modern chat cards. White; tinted when drawn.
 * Made in code so they need no image files.
 */
public final class ChatIcons {
    public enum Icon { EMOJI, CLIPBOARD, COORDS, SETTINGS }

    public static final int SIZE = 8;
    private static final int GRID = 16;
    private static final Map<Icon, Identifier> TEXTURES = new EnumMap<>(Icon.class);

    private ChatIcons() {
    }

    public static void draw(GuiGraphicsExtractor g, Icon icon, int x, int y, int argb) {
        Identifier id = TEXTURES.computeIfAbsent(icon, ChatIcons::upload);
        g.blit(dev.rtmkrptn.modernchat.compat.Mc.GUI_TEXTURED, id, x, y, 0f, 0f, SIZE, SIZE, GRID, GRID, GRID, GRID, argb);
    }

    private static Identifier upload(Icon icon) {
        NativeImage image = new NativeImage(GRID, GRID, true);
        for (int y = 0; y < GRID; y++) {
            for (int x = 0; x < GRID; x++) {
                image.setPixel(x, y, filled(icon, x + 0.5f, y + 0.5f) ? 0xFFFFFFFF : 0);
            }
        }
        Identifier id = Identifier.fromNamespaceAndPath("modernchat", "icon/" + icon.name().toLowerCase(java.util.Locale.ROOT));
        dev.rtmkrptn.modernchat.compat.Mc.registerImage(id, () -> "Modern Chat icon " + icon, image);
        return id;
    }

    /** Whether the texel centred at (x, y) is part of the icon. */
    static boolean filled(Icon icon, float x, float y) {
        return switch (icon) {
            case EMOJI -> smiley(x, y);
            case CLIPBOARD -> clipboard(x, y);
            case COORDS -> pin(x, y);
            case SETTINGS -> gear(x, y);
        };
    }

    private static float dist(float x, float y, float cx, float cy) {
        return (float) Math.hypot(x - cx, y - cy);
    }

    /** A round face with the eyes and smile cut out. */
    private static boolean smiley(float x, float y) {
        if (dist(x, y, 8, 8) > 7.45f) return false;
        boolean eye = y >= 4 && y < 7 && ((x >= 5 && x < 7) || (x >= 9 && x < 11));
        float d = dist(x, y, 8, 6.5f);
        boolean smile = y > 9 && d >= 3.6f && d < 5.0f && Math.abs(x - 8) < 4.2f;
        return !eye && !smile;
    }

    /** A board with a clip on top and three lines of "text" cut out. */
    private static boolean clipboard(float x, float y) {
        boolean clip = x >= 5 && x < 11 && y >= 0 && y < 4;
        boolean clipHole = x >= 7 && x < 9 && y >= 1 && y < 2;
        if (clip) return !clipHole;
        // A gap around the clip so it reads as a separate part.
        boolean gap = (y >= 4 && y < 5 && x >= 4 && x < 12) || (y < 4 && (x >= 4 && x < 5 || x >= 11 && x < 12));
        boolean board = x >= 2 && x < 14 && y >= 2 && y < 16
                && !((x < 3 || x >= 13) && (y < 3 || y >= 15)); // rounded corners
        if (!board || gap) return false;
        boolean line = x >= 5 && ((y >= 7 && y < 8 && x < 11) || (y >= 10 && y < 11 && x < 11) || (y >= 13 && y < 14 && x < 9));
        return !line;
    }

    /** A map pin: a round head with a hole, tapering to a point. */
    private static boolean pin(float x, float y) {
        float cy = 6.5f;
        if (dist(x, y, 8, cy) < 2.4f) return false;
        if (dist(x, y, 8, cy) <= 6.1f) return true;
        if (y < cy) return false;
        float half = 5.6f * (15.6f - y) / (15.6f - cy);
        return Math.abs(x - 8) <= half;
    }

    /** A cog with eight teeth and a hole. */
    private static boolean gear(float x, float y) {
        float d = dist(x, y, 8, 8);
        if (d < 2.9f) return false;
        double a = Math.atan2(y - 8, x - 8);
        boolean tooth = Math.cos(8 * a) > 0.25;
        return d <= (tooth ? 7.7f : 5.9f);
    }
}
