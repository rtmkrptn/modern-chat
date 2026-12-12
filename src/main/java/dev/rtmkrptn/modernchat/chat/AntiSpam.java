package dev.rtmkrptn.modernchat.chat;


import dev.rtmkrptn.modernchat.config.ModernChatConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.TranslatableContents;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Hides repeats: once someone has sent the same message more than {@code antiSpamRepeats} times,
 * each a short while after the one before, further copies are not shown on this client. Only
 * what this player sees changes; the server and other players are untouched. The player's own
 * messages and Modern Chat's notes are never hidden.
 */
public final class AntiSpam {
    /** A repeat counts as part of the same run when it comes within this long of the last one. */
    public static final long WINDOW_MS = 60_000;

    private record Run(int count, long lastMs) {
    }

    private static final Map<String, Run> RUNS = new HashMap<>();

    private AntiSpam() {
    }

    /** Whether {@code message} should be hidden as spam. Counts it either way. */
    public static boolean hide(Component message) {
        return hide(message, System.currentTimeMillis());
    }

    static boolean hide(Component message, long now) {
        int limit = ModernChatConfig.get().antiSpamRepeats;
        if (limit <= 0 || own(message)) return false;
        String text = message.getString();
        if (text.startsWith("[Modern Chat]")) return false;
        String key = text.strip().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
        if (key.isEmpty()) return false;
        if (RUNS.size() > 2000) RUNS.values().removeIf(r -> now - r.lastMs() > WINDOW_MS);
        Run previous = RUNS.get(key);
        int count = previous != null && now - previous.lastMs() <= WINDOW_MS ? previous.count() + 1 : 1;
        RUNS.put(key, new Run(count, now));
        return count > limit;
    }

    /** Forget every run (for tests, and when leaving a server). */
    public static void reset() {
        RUNS.clear();
    }

    /** The player's own message: vanilla's {@code <name> text} with their UUID, or one Modern Chat restyled as own. */
    private static boolean own(Component message) {
        if (ChatMessages.isOwn(message)) return true;
        var player = Minecraft.getInstance().player;
        if (player == null || !(message.getContents() instanceof TranslatableContents tr)
                || !tr.getKey().startsWith("chat.type.") || tr.getArgs().length < 1 || !(tr.getArgs()[0] instanceof Component name)) {
            return false;
        }
        UUID sender = dev.rtmkrptn.modernchat.compat.Mc.visit(name, (style, piece) -> style.getHoverEvent() instanceof HoverEvent.ShowEntity(HoverEvent.EntityTooltipInfo info)
                ? Optional.of(info.uuid) : Optional.<UUID>empty(), Style.EMPTY).orElse(null);
        return player.getUUID().equals(sender);
    }
}
