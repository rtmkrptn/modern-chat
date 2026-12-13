package dev.rtmkrptn.modernchat.emoji;

import dev.rtmkrptn.modernchat.ModernChatClient;
import dev.rtmkrptn.modernchat.config.ModernChatConfig;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Colour emoji (Twemoji, CC-BY 4.0) in chat. The images are one bitmap font,
 * {@code modernchat:emoji}, where emoji number n is the private-use code point U+F0000 + n (see
 * tools/EmojiPack.java). Incoming messages have each emoji, including multi-code-point ones
 * (flags, skin tones, families), swapped for its code point in that font; the picker draws the
 * same glyphs.
 */
public final class ColorEmoji {
    public static final FontDescription FONT = new FontDescription.Resource(Identifier.fromNamespaceAndPath("modernchat", "emoji"));
    /**
     * The game's own font without Modern Chat's colour emoji: the font's black-and-white symbols.
     * The default font draws single emoji in colour (for signs and books), so with colour emoji
     * off, chat draws its emoji in this one instead.
     */
    public static final FontDescription MONO = new FontDescription.Resource(Identifier.fromNamespaceAndPath("modernchat", "mono"));
    private static final int PUA = 0xF0000;

    /** One emoji. {@code visible}: shown in the picker (skin-tone variants and parts are not). */
    public record Entry(int index, String text, String name, String group, boolean visible) {
        public String glyph() {
            return Character.toString(PUA + index);
        }

        public Component component() {
            return Component.literal(glyph()).withStyle(Style.EMPTY.withFont(FONT));
        }
    }

    private static List<Entry> entries = List.of();
    private static Map<String, Entry> byText = Map.of();
    private static Set<Integer> starts = Set.of();
    private static int longest = 1;

    private ColorEmoji() {
    }

    public static boolean enabled() {
        return ModernChatConfig.get().colorEmoji && !entries.isEmpty();
    }

    public static List<Entry> entries() {
        return entries;
    }

    public static @Nullable Entry find(String text) {
        Entry e = byText.get(text);
        return e != null ? e : byText.get(text.replace("️", ""));
    }

    public static void load() {
        List<Entry> list = new ArrayList<>();
        Map<String, Entry> map = new HashMap<>();
        Set<Integer> first = new HashSet<>();
        int max = 1;
        try (InputStream in = ColorEmoji.class.getResourceAsStream("/assets/modernchat/emoji_data.tsv")) {
            if (in == null) throw new IOException("emoji_data.tsv missing");
            BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            String line;
            while ((line = reader.readLine()) != null) {
                String[] f = line.split("\t", 5);
                if (f.length < 5) continue;
                StringBuilder text = new StringBuilder();
                for (String hex : f[1].split("-")) text.appendCodePoint(Integer.parseInt(hex, 16));
                Entry e = new Entry(Integer.parseInt(f[0]), text.toString(), f[4], f[2], f[3].equals("1"));
                list.add(e);
                map.put(e.text(), e);
                // Without the variation selector (how many keyboards send them): only for
                // sequences, so a plain © or ↔ in text stays text.
                String bare = e.text().replace("️", "");
                if (!bare.equals(e.text()) && bare.codePointCount(0, bare.length()) > 1) map.putIfAbsent(bare, e);
                first.add(e.text().codePointAt(0));
                first.add(bare.codePointAt(0));
                max = Math.max(max, e.text().length());
            }
        } catch (IOException | RuntimeException ex) {
            ModernChatClient.LOGGER.warn("Colour emoji unavailable: {}", ex.toString());
        }
        entries = Collections.unmodifiableList(list);
        byText = map;
        starts = first;
        longest = max;
    }

    /** Whether {@code text} has an emoji in it at all. */
    public static boolean contains(String text) {
        for (int i = 0; i < text.length(); ) {
            int cp = text.codePointAt(i);
            if (starts.contains(cp) && match(text, i) != null) return true;
            i += Character.charCount(cp);
        }
        return false;
    }

    /** Chat input boxes that draw emoji sequences as one glyph (see {@link #formatInput}). */
    private static final java.util.Set<Object> INPUTS = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

    public static void markInput(Object box) {
        INPUTS.add(box);
    }

    /** Whether {@code box} draws its emoji itself now (in colour or black and white), holding {@code value}. */
    public static boolean inputActive(Object box, String value) {
        return !entries.isEmpty() && INPUTS.contains(box) && !value.startsWith("/");
    }

    /** How an emoji is drawn now: its colour glyph, or its own text in the black-and-white font. */
    private static Component glyphOf(Entry e) {
        return enabled() ? e.component() : Component.literal(e.text()).withStyle(Style.EMPTY.withFont(MONO));
    }

    /** End of the emoji sequence (two or more code points) starting at {@code at}, or -1. */
    private static int sequenceEnd(String text, int at) {
        int cp = text.codePointAt(at);
        if (!starts.contains(cp)) return -1;
        Entry e = match(text, at);
        return e != null && e.text().codePointCount(0, e.text().length()) > 1 ? at + e.text().length() : -1;
    }

    /** Positions the cursor may stand at: code point edges, never inside an emoji sequence. */
    private static int[] units(String text) {
        int[] out = new int[text.length() + 1];
        int n = 0;
        out[n++] = 0;
        for (int i = 0; i < text.length(); ) {
            int end = sequenceEnd(text, i);
            i = end > 0 ? end : i + Character.charCount(text.codePointAt(i));
            out[n++] = i;
        }
        return java.util.Arrays.copyOf(out, n);
    }

    /**
     * {@code pos} moved out of any emoji sequence it falls inside: to the sequence's end when
     * {@code dir > 0}, its start when {@code dir < 0}, else whichever is nearer.
     */
    public static int snap(String text, int pos, int dir) {
        if (pos <= 0 || pos >= text.length()) return pos;
        int[] u = units(text);
        int i = java.util.Arrays.binarySearch(u, pos);
        if (i >= 0) return pos;
        int after = -i - 1, a = u[after - 1], b = u[after];
        if (dir > 0) return b;
        if (dir < 0) return a;
        return pos - a <= b - pos ? a : b;
    }

    /** Width of one unit as the box draws it. */
    private static int unitWidth(String text, int from, int to, Font font) {
        if (sequenceEnd(text, from) == to) return font.width(glyphOf(match(text, from)));
        return font.width(text.substring(from, to));
    }

    /** Width of {@code text} as the box draws it, with emoji sequences as one glyph. */
    public static int inputWidth(String text, Font font) {
        net.minecraft.util.FormattedCharSequence f = formatInput(text, font);
        return f == null ? font.width(text) : font.width(f);
    }

    /** The longest start (or, with {@code tail}, end) of {@code text} that fits in {@code width}. */
    public static String inputFit(String text, int width, boolean tail, Font font) {
        int[] u = units(text);
        int used = 0;
        if (!tail) {
            int k = 0;
            while (k + 1 < u.length) {
                int w = unitWidth(text, u[k], u[k + 1], font);
                if (used + w > width) break;
                used += w;
                k++;
            }
            return text.substring(0, u[k]);
        }
        int k = u.length - 1;
        while (k > 0) {
            int w = unitWidth(text, u[k - 1], u[k], font);
            if (used + w > width) break;
            used += w;
            k--;
        }
        return text.substring(u[k]);
    }

    /**
     * Formats text in a chat box. In colour, each emoji made of several code points (people with
     * hair or skin tone, families, flags) is drawn as its one colour glyph; single emoji need
     * nothing, the game's font draws them in colour already. In black and white, every emoji is
     * drawn in {@link #MONO}. Returns null when there is nothing to change.
     */
    public static net.minecraft.util.@Nullable FormattedCharSequence formatInput(String text, Font font) {
        if (entries.isEmpty() || text.isEmpty()) return null;
        boolean colour = enabled();
        List<net.minecraft.util.FormattedCharSequence> parts = null;
        int plainFrom = 0;
        for (int i = 0; i < text.length(); ) {
            // In colour only sequences need it; black and white, every emoji moves off the default font.
            int end = colour ? sequenceEnd(text, i) : emojiEnd(text, i);
            if (end < 0) {
                i += Character.charCount(text.codePointAt(i));
                continue;
            }
            if (parts == null) parts = new ArrayList<>();
            if (i > plainFrom) parts.add(net.minecraft.util.FormattedCharSequence.forward(text.substring(plainFrom, i), Style.EMPTY));
            parts.add(glyphOf(match(text, i)).getVisualOrderText());
            i = end;
            plainFrom = i;
        }
        if (parts == null) return null;
        if (plainFrom < text.length()) parts.add(net.minecraft.util.FormattedCharSequence.forward(text.substring(plainFrom), Style.EMPTY));
        return net.minecraft.util.FormattedCharSequence.composite(parts);
    }

    /** End of the emoji (one code point or more) starting at {@code at}, or -1. */
    private static int emojiEnd(String text, int at) {
        if (!starts.contains(text.codePointAt(at))) return -1;
        Entry e = match(text, at);
        return e != null ? at + e.text().length() : -1;
    }

    /** The longest emoji starting at {@code at}, or null. */
    private static @Nullable Entry match(String text, int at) {
        for (int end = Math.min(text.length(), at + longest); end > at; end--) {
            if (end < text.length() && Character.isLowSurrogate(text.charAt(end))) continue;
            Entry e = byText.get(text.substring(at, end));
            if (e != null) return e;
        }
        return null;
    }

    /**
     * {@code message} with its emoji drawn as the setting says: in colour, or in the game font's black
     * and white. Keeps the message's top-level parts (Modern Chat's name / space / text layout relies
     * on them); returns the same object when there is nothing to do. Runs at layout, so changing the
     * setting and laying chat out again changes old messages too.
     */
    public static Component apply(Component message) {
        if (entries.isEmpty() || !contains(message.getString())) return message;
        if (message.getContents() == PlainTextContents.EMPTY && !message.getSiblings().isEmpty()) {
            MutableComponent out = Component.empty().withStyle(message.getStyle());
            for (Component part : message.getSiblings()) out.append(applyFlat(part));
            return out;
        }
        return applyFlat(message);
    }

    /** Any plain string, styled with {@code style}, its emoji drawn as the setting says. */
    public static MutableComponent text(String text, Style style) {
        MutableComponent out = Component.empty();
        appendWithEmoji(out, text, style);
        return out;
    }

    private static Component applyFlat(Component part) {
        if (!contains(part.getString())) return part;
        MutableComponent out = Component.empty();
        dev.rtmkrptn.modernchat.compat.Mc.visit(part, (style, text) -> {
            appendWithEmoji(out, text, style);
            return Optional.empty();
        }, Style.EMPTY);
        return out;
    }

    private static void appendWithEmoji(MutableComponent out, String text, Style style) {
        int plainFrom = 0;
        for (int i = 0; i < text.length(); ) {
            int cp = text.codePointAt(i);
            Entry e = starts.contains(cp) ? match(text, i) : null;
            if (e == null) {
                i += Character.charCount(cp);
                continue;
            }
            if (i > plainFrom) out.append(Component.literal(text.substring(plainFrom, i)).withStyle(style));
            if (enabled()) out.append(Component.literal(e.glyph()).withStyle(emojiStyle(style)));
            else out.append(Component.literal(e.text()).withStyle(style.withFont(MONO)));
            i += e.text().length();
            plainFrom = i;
        }
        if (plainFrom < text.length()) out.append(Component.literal(text.substring(plainFrom)).withStyle(style));
    }

    /** Emoji keep their colours: white (no tint), never bold or italic; links and hovers stay. */
    private static Style emojiStyle(Style style) {
        return style.withFont(FONT).withColor(0xFFFFFF).withBold(false).withItalic(false)
                .withUnderlined(false).withStrikethrough(false).withObfuscated(false);
    }
}
