package dev.rtmkrptn.modernchat.chat;

import dev.rtmkrptn.modernchat.config.ModernChatConfig;
import dev.rtmkrptn.modernchat.mixin.ChatComponentAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.chat.GuiMessage;

import java.util.List;
import java.util.Map;

/**
 * How long each message stays in the closed chat: Modern Chat's own decision, not vanilla's fade.
 * A message is either still in the closed chat or not; how it goes (fades, slides, collapses)
 * is the design system's exit animation, started the moment it times out (see ChatView).
 *
 * <ul>
 *   <li>A message stays {@link ModernChatConfig#closedChatSeconds} after it arrived; with
 *       <em>Fade messages by group</em>, after its group's newest message arrived, so a card
 *       goes as a whole.</li>
 *   <li><em>Always show last</em> keeps the newest messages (or the newest group) for as long as
 *       they are the newest; once a newer one takes their place they go at once.</li>
 * </ul>
 * Time is counted in GUI ticks (20 a second), the clock vanilla gives each message.
 */
public final class MessageLife {
    /** The last tick each message was kept on screen by "Always show last". */
    private static final Map<GuiMessage, Integer> KEPT_UNTIL = new com.google.common.collect.MapMaker().weakKeys().makeMap();

    private MessageLife() {
    }

    /** The clock: GUI ticks. */
    public static int now() {
        return dev.rtmkrptn.modernchat.compat.Mc.guiTicks();
    }

    /** How long a message stays in the closed chat, in ticks. */
    public static int duration() {
        return ModernChatConfig.get().closedChatSeconds * 20;
    }

    /** Whether {@code message} arrived within the last couple of ticks. */
    public static boolean justArrived(GuiMessage message) {
        return now() - message.addedTime() <= 2;
    }

    private static boolean preview;

    /** While the Appearance screen is open every message stays, as a preview of the theme. */
    public static void preview(boolean on) {
        preview = on;
    }

    /** Whether the Appearance screen's preview is on. */
    public static boolean previewing() {
        return preview;
    }

    /** Whether {@code message} is still in the closed chat (when it fits there). */
    public static boolean inClosedChat(GuiMessage message) {
        if (preview) return true;
        int now = now();
        if (kept(message)) {
            KEPT_UNTIL.put(message, now);
            return true;
        }
        // Kept until moments ago: a newer message took its place, so it goes now.
        if (KEPT_UNTIL.containsKey(message)) return false;
        return now - lastArrival(message) < duration();
    }

    /** When the clock for {@code message} started: its arrival, or its group's newest arrival. */
    public static int lastArrival(GuiMessage message) {
        int own = message.addedTime();
        if (!ChatMessages.enabled() || !ModernChatConfig.get().fadeByGroup) return own;
        ChatMessages.Meta meta = ChatMessages.meta(message.content());
        return meta == null ? own : Math.max(own, meta.group().lastArrival());
    }

    /**
     * The old line-by-line renderer (see FadeCollapse) fades by vanilla's clock: the tick that
     * clock should count from so a line goes when this model says it does, over vanilla's last second.
     */
    public static int vanillaFadeFrom(GuiMessage message, int own) {
        int now = now();
        if (kept(message)) {
            KEPT_UNTIL.put(message, now);
            return now;
        }
        Integer keptUntil = KEPT_UNTIL.get(message);
        int from = keptUntil != null ? Math.max(own, keptUntil - (200 - 20)) : lastArrival(message);
        // Vanilla's line is gone 200 ticks after its time; shift it so it goes after ours.
        return from + duration() - 200;
    }

    // ---- always show last ---------------------------------------------------------------------

    /** Whether "Always show last" keeps {@code message} right now. */
    public static boolean kept(GuiMessage message) {
        ModernChatConfig config = ModernChatConfig.get();
        if (config.keepLastMessages == ModernChatConfig.KEEP_LAST_GROUP) return inNewestGroup(message);
        return config.keepLastMessages > 0 && amongNewest(message, config.keepLastMessages);
    }

    private static List<GuiMessage> all() {
        return ((ChatComponentAccessor) dev.rtmkrptn.modernchat.compat.Mc.chat()).modernchat$allMessages();
    }

    /**
     * Whether {@code message} is one of the {@code count} newest messages in chat that may be
     * kept. System messages and messages with links or pictures count only if the settings say
     * so; the others go as usual and do not take a place.
     */
    private static boolean amongNewest(GuiMessage message, int count) {
        if (!keepable(message)) return false;
        List<GuiMessage> all = all();
        int seen = 0;
        for (int i = 0; i < all.size() && seen < count; i++) {
            GuiMessage m = all.get(i);
            if (!keepable(m)) continue;
            if (m == message) return true;
            seen++;
        }
        return false;
    }

    /** Whether {@code message} is in the newest keepable message's group (card, run of bubbles). */
    private static boolean inNewestGroup(GuiMessage message) {
        if (!keepable(message)) return false;
        for (GuiMessage m : all()) {
            if (!keepable(m)) continue;
            if (m == message) return true;
            ChatMessages.Meta newest = ChatMessages.meta(m.content());
            ChatMessages.Meta mine = ChatMessages.meta(message.content());
            return newest != null && mine != null && newest.group() == mine.group();
        }
        return false;
    }

    private static boolean keepable(GuiMessage message) {
        ModernChatConfig config = ModernChatConfig.get();
        if (!config.keepSystemMessages && !ChatMessages.fromPlayer(message)) return false;
        return config.keepMediaMessages || dev.rtmkrptn.modernchat.media.MediaLinks.allRefsIn(message.content()).isEmpty();
    }
}
