package dev.rtmkrptn.modernchat.emoji;

import net.minecraft.client.gui.components.EditBox;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Finds the {@code :partial} word under the chat cursor and swaps it for an emoji. Drives both the
 * suggestion popup and Tab completion.
 */
public final class EmojiCompleter {
    private static final Pattern PARTIAL = Pattern.compile("(?:^|[\\s(\\[])(:[a-z0-9_+\\-]{1,32})$");
    public static final int MAX_SUGGESTIONS = 8;

    /** A {@code :partial} token ending at the cursor and the shortcodes that match it. */
    public record Match(int tokenStart, int cursor, String prefix, List<String> names) {
    }

    private EmojiCompleter() {
    }

    /**
     * @param minChars how many characters after the colon before matching; the popup uses 2 so
     *                 that typing an emoticon like {@code :D} does not pop anything up.
     */
    public static @Nullable Match find(String value, int cursor, int minChars) {
        if (cursor < 0 || cursor > value.length()) return null;
        Matcher m = PARTIAL.matcher(value.substring(0, cursor));
        if (!m.find()) return null;
        String token = m.group(1);
        if (token.length() - 1 < minChars) return null;
        List<String> names = EmojiRegistry.complete(token.substring(1), MAX_SUGGESTIONS);
        if (names.isEmpty()) return null;
        return new Match(cursor - token.length(), cursor, token.substring(1), names);
    }

    /** Replaces the token with the emoji itself, so the input shows exactly what will be sent. */
    public static void accept(EditBox input, Match match, String name) {
        String emoji = EmojiRegistry.get(name);
        if (emoji == null) return;
        String value = input.getValue();
        String next = value.substring(0, match.tokenStart()) + emoji + value.substring(match.cursor());
        input.setValue(next);
        int pos = match.tokenStart() + emoji.length();
        input.setCursorPosition(pos);
        input.setHighlightPos(pos);
    }
}
