package dev.rtmkrptn.modernchat.design.theme;

import dev.rtmkrptn.modernchat.design.Look;
import dev.rtmkrptn.modernchat.design.messenger.MessengerTokens;
import dev.rtmkrptn.modernchat.design.modern.ModernTokens;

/**
 * One design system's editable values: colours, opacity, sizes, spacing and motion. Each style
 * has its own theme, saved as {@code config/modernchat/themes/<style>.json}; the defaults are the
 * style as it ships (see {@link #defaults}). Colours are {@code "#RRGGBB"}.
 *
 * <p>Not every value means something in every style: Classic is vanilla's chat, so it has no
 * card spacing or roundness; Modern has dividers and an accent edge; Messenger has service pills.
 * {@link #has} says which apply.
 */
public final class Theme {
    // ---- colours ----
    /** Everyone else's cards or bubbles; Classic: the strip behind each line. */
    public String surface = "#14171D";
    /** Your own cards or bubbles. */
    public String ownSurface = "#16273F";
    /** Messenger's centred pills (joins, deaths, command replies). */
    public String serviceSurface = "#0E1621";
    /** Modern: the edge of your own cards. */
    public String accent = "#5B8CFF";
    /** Modern: the line between messages joined in one card, on others' cards and on yours. */
    public String divider = "#2A303A";
    public String ownDivider = "#2A4466";
    /** The time, on others' messages and on yours. */
    public String time = "#7C8594";
    public String ownTime = "#8FB3D9";

    // ---- opacity, 0 to 1 ----
    /** Cards, bubbles or strips. */
    public float opacity = 0.75f;
    /** Text. */
    public float textOpacity = 1f;

    // ---- size ----
    /** Text size, 0 to 1 (vanilla's Text Size: 1 is full size). */
    public float textSize = 1f;
    /** Chat width in GUI pixels (40 to 320). */
    public int width = 320;
    /** Chat height while open and while closed, in GUI pixels (20 to 180). */
    public int heightOpen = 180;
    public int heightClosed = 90;
    /** Extra space between lines, 0 to 1 (vanilla's Line Spacing). */
    public float lineSpacing = 0f;

    // ---- spacing, GUI pixels ----
    public int padX = 4;
    public int padY = 2;
    /** Between messages of one card or run. */
    public int gapJoined = 5;
    /** Between cards or runs. */
    public int gapSeparate = 8;
    /** Corner roundness, 0 (square) to {@link Corners#MAX}. */
    public int roundness = 2;

    // ---- motion ----
    /** Animation speed, 0.25 (slow) to 3 (fast); 1 as designed. */
    public float speed = 1f;
    /** How far a new message swings past its place, 0 to 1 (styles with a bouncy arrival). */
    public float bounce = 0f;

    /** The kinds of value a theme holds; which apply depends on the style. */
    public enum Part { SURFACE, OWN_SURFACE, SERVICE, ACCENT, DIVIDER, TIME, CARD_SPACING, ROUNDNESS, BOUNCE, LINE_SPACING }

    /** Whether {@code part} means something in {@code look}'s style. */
    public static boolean has(Look look, Part part) {
        return switch (look) {
            case CLASSIC -> part == Part.SURFACE || part == Part.LINE_SPACING;
            case MODERN -> part != Part.SERVICE && part != Part.BOUNCE && part != Part.LINE_SPACING;
            case MESSENGER -> part != Part.ACCENT && part != Part.DIVIDER && part != Part.LINE_SPACING;
        };
    }

    /**
     * The style as it ships: its tokens. Sizes start from the player's vanilla chat settings, so
     * nothing moves when the theme is first made.
     */
    public static Theme defaults(Look look) {
        Theme t = new Theme();
        net.minecraft.client.Options o = net.minecraft.client.Minecraft.getInstance().options;
        t.textSize = o.chatScale().get().floatValue();
        t.width = net.minecraft.client.gui.components.ChatComponent.getWidth(o.chatWidth().get());
        t.heightOpen = net.minecraft.client.gui.components.ChatComponent.getHeight(o.chatHeightFocused().get());
        t.heightClosed = net.minecraft.client.gui.components.ChatComponent.getHeight(o.chatHeightUnfocused().get());
        switch (look) {
            case CLASSIC -> {
                t.surface = hex(0x000000);
                t.opacity = dev.rtmkrptn.modernchat.design.classic.ClassicTokens.OPACITY;
                t.padX = 0;
                t.padY = 0;
                t.gapJoined = 0;
                t.gapSeparate = 0;
                t.roundness = 0;
            }
            case MODERN -> {
                t.surface = hex(ModernTokens.CARD);
                t.ownSurface = hex(ModernTokens.OWN_CARD);
                t.accent = hex(ModernTokens.OWN_ACCENT);
                t.divider = hex(ModernTokens.DIVIDER);
                t.ownDivider = hex(ModernTokens.OWN_DIVIDER);
                t.time = hex(ModernTokens.TIME);
                t.ownTime = hex(ModernTokens.OWN_TIME);
                t.opacity = ModernTokens.OPACITY;
                t.padX = ModernTokens.PAD_X;
                t.padY = ModernTokens.PAD_Y;
                t.gapJoined = ModernTokens.GAP_JOINED;
                t.gapSeparate = ModernTokens.GAP_SEPARATE;
                t.roundness = ModernTokens.ROUNDNESS;
            }
            case MESSENGER -> {
                t.surface = hex(MessengerTokens.INCOMING);
                t.ownSurface = hex(MessengerTokens.OWN);
                t.serviceSurface = hex(MessengerTokens.SERVICE);
                t.time = hex(MessengerTokens.TIME);
                t.ownTime = hex(MessengerTokens.OWN_TIME);
                t.opacity = MessengerTokens.OPACITY;
                t.padX = MessengerTokens.PAD_X;
                t.padY = MessengerTokens.PAD_Y;
                t.gapJoined = MessengerTokens.GAP_JOINED;
                t.gapSeparate = MessengerTokens.GAP_SEPARATE;
                t.roundness = MessengerTokens.ROUNDNESS;
                t.bounce = MessengerTokens.BOUNCE;
            }
        }
        return t;
    }

    /** Puts every value in its range and every colour in shape; returns this. */
    public Theme valid(Theme fallback) {
        surface = color(surface, fallback.surface);
        ownSurface = color(ownSurface, fallback.ownSurface);
        serviceSurface = color(serviceSurface, fallback.serviceSurface);
        accent = color(accent, fallback.accent);
        divider = color(divider, fallback.divider);
        ownDivider = color(ownDivider, fallback.ownDivider);
        time = color(time, fallback.time);
        ownTime = color(ownTime, fallback.ownTime);
        opacity = Math.clamp(opacity, 0, 1);
        textOpacity = Math.clamp(textOpacity, 0.1f, 1);
        textSize = Math.clamp(textSize, 0.25f, 1);
        width = Math.clamp(width, 40, 320);
        heightOpen = Math.clamp(heightOpen, 20, 180);
        heightClosed = Math.clamp(heightClosed, 20, 180);
        lineSpacing = Math.clamp(lineSpacing, 0, 1);
        padX = Math.clamp(padX, 0, 16);
        padY = Math.clamp(padY, 0, 8);
        gapJoined = Math.clamp(gapJoined, 0, 16);
        gapSeparate = Math.clamp(gapSeparate, 0, 24);
        roundness = Math.clamp(roundness, 0, Corners.MAX);
        speed = Math.clamp(speed, 0.25f, 3);
        bounce = Math.clamp(bounce, 0, 1);
        return this;
    }

    private static String color(String value, String fallback) {
        return parse(value) == null ? fallback : value.trim().toUpperCase(java.util.Locale.ROOT);
    }

    /** {@code "#RRGGBB"} (or {@code "RRGGBB"}) as 0xRRGGBB, or null when it isn't a colour. */
    public static Integer parse(String value) {
        if (value == null) return null;
        String v = value.trim();
        if (v.startsWith("#")) v = v.substring(1);
        if (v.length() != 6) return null;
        try {
            return Integer.parseInt(v, 16);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public static String hex(int rgb) {
        return String.format(java.util.Locale.ROOT, "#%06X", rgb & 0xFFFFFF);
    }

    public Theme copy() {
        Theme t = new Theme();
        for (java.lang.reflect.Field f : Theme.class.getFields()) {
            if (java.lang.reflect.Modifier.isStatic(f.getModifiers())) continue;
            try {
                f.set(t, f.get(this));
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        }
        return t;
    }

    // ---- read by the systems: colours as numbers, cached ----
    private transient int[] rgb;

    /** Forgets the cached colours, after a colour changed. */
    public void changed() {
        rgb = null;
    }

    public int rgb(Color c) {
        int[] cache = rgb;
        if (cache == null) {
            String[] all = {surface, ownSurface, serviceSurface, accent, divider, ownDivider, time, ownTime};
            cache = new int[all.length];
            for (int i = 0; i < all.length; i++) {
                Integer v = parse(all[i]);
                cache[i] = v == null ? 0xFF00FF : v;
            }
            rgb = cache;
        }
        return cache[c.ordinal()];
    }

    /** The theme's colours, in field order. */
    public enum Color { SURFACE, OWN_SURFACE, SERVICE, ACCENT, DIVIDER, OWN_DIVIDER, TIME, OWN_TIME }
}
