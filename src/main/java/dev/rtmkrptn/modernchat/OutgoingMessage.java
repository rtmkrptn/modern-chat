package dev.rtmkrptn.modernchat;

import dev.rtmkrptn.modernchat.config.ModernChatConfig;
import dev.rtmkrptn.modernchat.coords.CoordinateShare;
import dev.rtmkrptn.modernchat.emoji.EmojiRegistry;
import net.minecraft.client.Minecraft;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Rewrites what the player typed just before it is sent: {@code :coords:} / {@code :here:} become
 * the player's position, and known {@code :shortcodes:} become emoji. Applies to plain chat and
 * to commands whose argument is chat text; other commands are left untouched, so a shortcode
 * inside, say, a sign or book command argument stays literal.
 */
public final class OutgoingMessage {
    private static final Set<String> CHAT_COMMANDS = Set.of("msg", "tell", "w", "whisper", "me", "say", "teammsg", "tm", "r", "reply");
    private static final Pattern COORDS = Pattern.compile(":(?:coords|here):");

    private OutgoingMessage() {
    }

    public static String process(String message) {
        if (message.isEmpty() || message.indexOf(':') < 0) return message;
        if (message.startsWith("/") && !isChatCommand(message)) return message;

        String out = message;
        if (COORDS.matcher(out).find()) {
            String coords = CoordinateShare.format(Minecraft.getInstance());
            if (coords != null) {
                out = COORDS.matcher(out).replaceAll(java.util.regex.Matcher.quoteReplacement(coords));
            } else {
                CoordinateShare.tellDisabled(); // leave the literal text; it gives nothing away
            }
        }
        if (ModernChatConfig.get().expandEmojiInOutgoingChat) {
            out = EmojiRegistry.expand(out);
        }
        return out;
    }

    private static boolean isChatCommand(String message) {
        int space = message.indexOf(' ');
        String name = (space < 0 ? message.substring(1) : message.substring(1, space)).toLowerCase(Locale.ROOT);
        return CHAT_COMMANDS.contains(name);
    }
}
