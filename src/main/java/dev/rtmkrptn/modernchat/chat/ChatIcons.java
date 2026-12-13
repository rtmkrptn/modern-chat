package dev.rtmkrptn.modernchat.chat;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

import dev.rtmkrptn.modernchat.api.ChatActions;

import java.util.EnumMap;
import java.util.Map;

/**
 * The chat toolbar's icons: solid pixel-art glyphs on a 16x16 grid, drawn at 8x8 GUI pixels, so
 * their pixels are half the game's, like the modern chat cards. White; tinted when drawn.
 * Made in code so they need no image files.
 */
public final class ChatIcons {
    public enum Icon { EMOJI, CLIPBOARD, COORDS, SETTINGS, SOUND_ON, SOUND_OFF, MORE, ADD, REMOVE, EDIT }

    public static final int SIZE = 8;
    private static final int GRID = 16;
    private static final Map<String, Identifier> TEXTURES = new java.util.HashMap<>();
    private static final Map<Icon, ChatActions.Icon.Shape> SHAPES = new EnumMap<>(Icon.class);

    private ChatIcons() {
    }

    /** {@code icon} as a shape for {@link ChatActions}. */
    public static ChatActions.Icon.Shape shape(Icon icon) {
        return SHAPES.computeIfAbsent(icon, i -> new ChatActions.Icon.Shape(
                "modernchat:" + i.name().toLowerCase(java.util.Locale.ROOT), (x, y) -> filled(i, x, y)));
    }

    public static void draw(GuiGraphicsExtractor g, Icon icon, int x, int y, int argb) {
        draw(g, shape(icon), x, y, argb);
    }

    /** Draws a shape icon {@link #SIZE} square at (x, y), tinted {@code argb}. */
    public static void draw(GuiGraphicsExtractor g, ChatActions.Icon.Shape shape, int x, int y, int argb) {
        Identifier id = TEXTURES.computeIfAbsent(shape.id(), k -> upload(shape));
        g.blit(dev.rtmkrptn.modernchat.compat.Mc.GUI_TEXTURED, id, x, y, 0f, 0f, SIZE, SIZE, GRID, GRID, GRID, GRID, argb);
    }

    /** Draws any action icon centred in the box (x, y, w, h): a shape, or its text (emoji in colour). */
    public static void draw(GuiGraphicsExtractor g, ChatActions.Icon icon, int x, int y, int w, int h, int argb) {
        switch (icon) {
            case ChatActions.Icon.Shape shape -> draw(g, shape, x + (w - SIZE) / 2, y + (h - SIZE) / 2, argb);
            case ChatActions.Icon.Glyph glyph -> {
                var font = Minecraft.getInstance().font;
                var text = dev.rtmkrptn.modernchat.emoji.ColorEmoji.text(glyph.text(), net.minecraft.network.chat.Style.EMPTY);
                g.text(font, text, x + (w - font.width(text)) / 2, y + (h - font.lineHeight) / 2 + 1, argb, false);
            }
        }
    }

    private static Identifier upload(ChatActions.Icon.Shape shape) {
        NativeImage image = new NativeImage(GRID, GRID, true);
        for (int y = 0; y < GRID; y++) {
            for (int x = 0; x < GRID; x++) {
                image.setPixel(x, y, shape.filled().filled(x + 0.5f, y + 0.5f) ? 0xFFFFFFFF : 0);
            }
        }
        String path = shape.id().toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9_./-]", "_");
        Identifier id = Identifier.fromNamespaceAndPath("modernchat", "icon/" + path);
        dev.rtmkrptn.modernchat.compat.Mc.registerImage(id, () -> "Chat icon " + shape.id(), image);
        return id;
    }

    /** Whether the texel centred at (x, y) is part of the icon. */
    static boolean filled(Icon icon, float x, float y) {
        return switch (icon) {
            case EMOJI -> smiley(x, y);
            case CLIPBOARD -> clipboard(x, y);
            case COORDS -> pin(x, y);
            case SETTINGS -> gear(x, y);
            case SOUND_ON -> speaker(x / GRID, y / GRID) || waves(x / GRID, y / GRID);
            case SOUND_OFF -> speaker(x / GRID, y / GRID) || cross(x / GRID, y / GRID);
            case MORE -> dist(x, y, 3, 8) <= 1.6f || dist(x, y, 8, 8) <= 1.6f || dist(x, y, 13, 8) <= 1.6f;
            case ADD -> Math.abs(x - 8) <= 1.1f && y >= 2 && y < 14 || Math.abs(y - 8) <= 1.1f && x >= 2 && x < 14;
            case REMOVE -> Math.abs(y - 8) <= 1.1f && x >= 2 && x < 14;
            case EDIT -> pencil(x, y);
        };
    }

    /** A speaker facing right, in the left half (u, v: 0 to 1 across the grid). */
    private static boolean speaker(float u, float v) {
        float dv = Math.abs(v - 0.5f);
        if (u >= 0.16f && u <= 0.32f) return dv <= 0.12f;
        if (u > 0.32f && u <= 0.5f) return dv <= 0.12f + (u - 0.32f) / 0.18f * 0.2f;
        return false;
    }

    /** Two sound waves to the right of the speaker. */
    private static boolean waves(float u, float v) {
        float du = u - 0.5f, dv = v - 0.5f;
        if (du <= 0 || Math.abs(Math.atan2(dv, du)) > 0.85) return false;
        float d = (float) Math.hypot(du, dv);
        return Math.abs(d - 0.16f) < 0.05f || Math.abs(d - 0.36f) < 0.05f;
    }

    /** A cross to the right of the speaker: muted. */
    private static boolean cross(float u, float v) {
        float du = u - 0.72f, dv = v - 0.5f;
        if (Math.abs(du) > 0.16f || Math.abs(dv) > 0.16f) return false;
        return Math.abs(du - dv) < 0.07f || Math.abs(du + dv) < 0.07f;
    }

    /** A pencil lying from the bottom left to the top right, its tip at the bottom left. */
    private static boolean pencil(float x, float y) {
        // Along the pencil (a) from the tip, and across it (b).
        float a = ((x - 2) + (14 - y)) / 1.4142f;
        float b = ((x - 2) - (14 - y)) / 1.4142f;
        if (a < 0 || a > 16) return false;
        float half = a < 4 ? a * 0.55f : 2.2f;
        boolean collar = a > 12 && a < 13.2f;
        return Math.abs(b) <= half && !collar;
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
