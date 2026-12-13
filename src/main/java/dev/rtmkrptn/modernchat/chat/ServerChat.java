package dev.rtmkrptn.modernchat.chat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import org.jspecify.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Finds the player in chat lines that servers format themselves. Chat plugins send player chat
 * as ready-made text, such as {@code (G) [KD] (EXTREME) LADA_80 #LipsiHA » hi}, not vanilla's
 * {@code <Name> hi} with the sender attached, so the player has to be found in the text.
 *
 * <p>The line is split at the first separator ({@code »}, {@code ➠}, {@code ->}, {@code :}…)
 * that has a player name before it. The name is, in order of trust: a word that is an online
 * player's name (the tab list), the name in a click ({@code /msg Name}) or hover on the text, or,
 * after a clear arrow-like separator only, the last name-like word that is not inside brackets
 * and is not a {@code #tag}. Ranks, clan tags and channel markers around it are "junk": with
 * {@code antiJunk} on, only the name is kept.
 */
public final class ServerChat {
    /** Separators that only ever end a sender: a guessed name is fine before them. */
    private static final String[] STRONG = {"»", "➠", "➡", "→", "⇨", "⇒", "⟶", "▶", "►", "≫", "⋙", ">>", "->", "=>", "⏵", "➜", "➤"};
    /** Separators that also appear in ordinary text: only a confirmed name counts before them. */
    private static final String[] WEAK = {":", "|", ">", "-"};
    /** The longest sender part looked at, in characters. */
    private static final int MAX_PREFIX = 96;
    private static final Pattern NAME = Pattern.compile("(?<![A-Za-z0-9_#@&§])([A-Za-z0-9_]{3,16})(?![A-Za-z0-9_])");
    private static final Pattern ANGLE = Pattern.compile("^\\s*<([A-Za-z0-9_]{3,16})>\\s");

    /**
     * A player's line, split up. Offsets are in the line's plain text.
     *
     * @param sender    the player's id: from the tab list or the text, else one made from the name
     * @param known     whether {@code sender} is the player's real id (a head can be drawn)
     */
    public record Parsed(String name, UUID sender, boolean known, int nameStart, int nameEnd, int bodyStart) {
    }

    private ServerChat() {
    }

    /** The player who sent {@code message}, if it reads as a player's chat line. */
    public static @Nullable Parsed parse(Component message) {
        String text = message.getString();
        if (text.isEmpty()) return null;
        List<Piece> pieces = pieces(message);

        Matcher angle = ANGLE.matcher(text);
        if (angle.find()) {
            Parsed p = confirm(angle.group(1), angle.start(1), angle.end(1), angle.end(), pieces, true);
            if (p != null) return p;
        }

        // Every separator position in reading order; the first that has a sender before it wins.
        int limit = Math.min(text.length(), MAX_PREFIX);
        for (int at = 1; at < limit; at++) {
            String sep = separatorAt(text, at);
            if (sep == null) continue;
            boolean strong = isStrong(sep);
            int bodyStart = at + sep.length();
            if (!strong && (bodyStart >= text.length() || text.charAt(bodyStart) != ' ')) continue; // "12:30", "a-b"
            Parsed p = sender(text.substring(0, at), bodyStart, pieces, strong);
            if (p != null) return p;
            at += sep.length() - 1;
        }
        return null;
    }

    private static @Nullable String separatorAt(String text, int at) {
        for (String s : STRONG) if (text.startsWith(s, at)) return s;
        for (String s : WEAK) if (text.startsWith(s, at)) return s;
        return null;
    }

    private static boolean isStrong(String sep) {
        for (String s : STRONG) if (s.equals(sep)) return true;
        return false;
    }

    /** Finds the sender in the text before a separator. */
    private static @Nullable Parsed sender(String prefix, int bodyStart, List<Piece> pieces, boolean strong) {
        String masked = maskBrackets(prefix);
        List<int[]> words = new ArrayList<>();
        Matcher m = NAME.matcher(masked);
        while (m.find()) {
            if (m.group(1).chars().allMatch(Character::isDigit)) continue;
            words.add(new int[]{m.start(1), m.end(1)});
        }
        if (words.isEmpty()) return null;

        // 1. An online player's name, the last one if several (a clan can share a name's look).
        for (int i = words.size() - 1; i >= 0; i--) {
            int[] w = words.get(i);
            PlayerInfo info = online(prefix.substring(w[0], w[1]));
            if (info != null) {
                return new Parsed(info.getProfile().name(), info.getProfile().id(), true, w[0], w[1], bodyStart);
            }
        }
        // 2. The name the text itself points at: a hover with the player, or a click to message them.
        for (int i = words.size() - 1; i >= 0; i--) {
            int[] w = words.get(i);
            String word = prefix.substring(w[0], w[1]);
            for (Piece piece : pieces) {
                if (piece.end <= w[0] || piece.start >= w[1]) continue;
                UUID id = hoverEntity(piece.style);
                if (id != null) return new Parsed(word, id, true, w[0], w[1], bodyStart);
            }
            for (Piece piece : pieces) {
                if (piece.start >= prefix.length()) break;
                if (clickNames(piece.style, word)) return new Parsed(word, madeUp(word), false, w[0], w[1], bodyStart);
            }
        }
        // 3. After an arrow-like separator, the last name-like word: only when what stands before
        // it looks like ranks and tags, not like a sentence ("Check System Settings → Sound").
        if (!strong || !looksLikeSenderPart(prefix, masked, words, pieces)) return null;
        int[] w = words.getLast();
        String word = prefix.substring(w[0], w[1]);
        return new Parsed(word, madeUp(word), false, w[0], w[1], bodyStart);
    }

    /**
     * Whether the text before a separator reads as "ranks, tags, name" rather than as words of a
     * sentence: no sentence punctuation, few loose words, and something that marks the extras
     * (brackets, symbols, a #tag or a change of colour). A lone word passes.
     */
    private static boolean looksLikeSenderPart(String prefix, String masked, List<int[]> words, List<Piece> pieces) {
        if (masked.isBlank()) return false;
        if (words.size() == 1 && masked.strip().equals(masked.substring(words.getFirst()[0], words.getFirst()[1]))) return true;
        if (words.size() > 3) return false;
        for (int i = 0; i + 1 < masked.length(); i++) {
            if (".,!?;".indexOf(masked.charAt(i)) >= 0 && masked.charAt(i + 1) == ' ') return false;
        }
        if (!masked.equals(prefix)) return true; // brackets
        for (int i = 0; i < prefix.length(); i++) {
            char c = prefix.charAt(i);
            if (!Character.isLetterOrDigit(c) && c != '_' && !Character.isWhitespace(c)) return true; // ✦, |, #, $
        }
        Style first = null;
        for (Piece piece : pieces) {
            if (piece.start() >= prefix.length()) break;
            if (piece.text().isBlank()) continue;
            if (first == null) first = piece.style();
            else if (!java.util.Objects.equals(first.getColor(), piece.style().getColor())) return true; // coloured rank
        }
        return false;
    }

    /** {@code <Name> text}: a name in angle brackets needs no confirming. */
    private static @Nullable Parsed confirm(String word, int start, int end, int bodyStart, List<Piece> pieces, boolean sure) {
        PlayerInfo info = online(word);
        if (info != null) return new Parsed(info.getProfile().name(), info.getProfile().id(), true, start, end, bodyStart);
        return sure ? new Parsed(word, madeUp(word), false, start, end, bodyStart) : null;
    }

    /** Blanks out what is inside brackets: ranks and tags, such as {@code [VIP]} or {@code (G)}. */
    private static String maskBrackets(String s) {
        StringBuilder out = new StringBuilder(s.length());
        int depth = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            boolean open = c == '[' || c == '(' || c == '{' || c == '⟦' || c == '「' || c == '【';
            boolean close = c == ']' || c == ')' || c == '}' || c == '⟧' || c == '」' || c == '】';
            if (open) depth++;
            out.append(depth > 0 || close ? ' ' : c);
            if (close && depth > 0) depth--;
        }
        return out.toString();
    }

    private static @Nullable PlayerInfo online(String name) {
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        if (connection == null) return null;
        try {
            return connection.getPlayerInfoIgnoreCase(name);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static @Nullable UUID hoverEntity(Style style) {
        return style.getHoverEvent() instanceof HoverEvent.ShowEntity(HoverEvent.EntityTooltipInfo info) ? info.uuid : null;
    }

    /** Whether a click on this piece messages or looks up {@code name} ({@code /msg Name}, {@code /tell Name}…). */
    private static boolean clickNames(Style style, String name) {
        String command = switch (style.getClickEvent()) {
            case ClickEvent.SuggestCommand(String c) -> c;
            case ClickEvent.RunCommand(String c) -> c;
            case null, default -> null;
        };
        if (command == null) return false;
        for (String part : command.split("[\\s:]+")) {
            if (part.equalsIgnoreCase(name)) return true;
        }
        return false;
    }

    /** A stable id for a player known only by name, so their lines still group. */
    private static UUID madeUp(String name) {
        return UUID.nameUUIDFromBytes(("modernchat-name:" + name.toLowerCase(Locale.ROOT)).getBytes(StandardCharsets.UTF_8));
    }

    // ---- cutting a styled line into parts --------------------------------------------------

    private record Piece(int start, int end, String text, Style style) {
    }

    private static List<Piece> pieces(Component message) {
        List<Piece> out = new ArrayList<>();
        int[] at = {0};
        dev.rtmkrptn.modernchat.compat.Mc.visit(message, (style, text) -> {
            if (!text.isEmpty()) out.add(new Piece(at[0], at[0] + text.length(), text, style));
            at[0] += text.length();
            return Optional.empty();
        }, Style.EMPTY);
        return out;
    }

    /** The characters {@code [from, to)} of {@code message}, each keeping its style (colour, click, hover). */
    public static MutableComponent slice(Component message, int from, int to) {
        MutableComponent out = Component.empty();
        for (Piece p : pieces(message)) {
            int a = Math.max(from, p.start), b = Math.min(to, p.end);
            if (b > a) out.append(Component.literal(p.text.substring(a - p.start, b - p.start)).setStyle(p.style));
        }
        return out;
    }

    /** The colour of the name's first character, if the server gave it one. */
    public static @Nullable Integer colorAt(Component message, int index) {
        for (Piece p : pieces(message)) {
            if (index >= p.start && index < p.end) {
                return p.style.getColor() == null ? null : p.style.getColor().getValue();
            }
        }
        return null;
    }

    /** How many spaces start {@code text} at {@code from}. */
    public static int skipSpaces(String text, int from) {
        int i = from;
        while (i < text.length() && Character.isWhitespace(text.charAt(i))) i++;
        return i;
    }

    /** Whether {@code text} ends in whitespace before {@code at}: trims the sender part's tail. */
    public static int trimEnd(String text, int at) {
        int i = at;
        while (i > 0 && Character.isWhitespace(text.charAt(i - 1))) i--;
        return i;
    }
}
