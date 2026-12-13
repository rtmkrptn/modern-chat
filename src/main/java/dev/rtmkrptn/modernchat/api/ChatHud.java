package dev.rtmkrptn.modernchat.api;

import dev.rtmkrptn.modernchat.chat.ChatLayoutState;
import dev.rtmkrptn.modernchat.design.Design;
import net.minecraft.client.Minecraft;
import org.jspecify.annotations.Nullable;

import java.util.function.IntSupplier;

/**
 * The closed chat, the messages on the game screen while chat is not open. A mod can keep space
 * free under its newest message for a widget of its own there; the messages then sit above it.
 * Where the widget goes is the current chat style's to say: {@link #slot()}.
 */
public final class ChatHud {
    /** Vanilla draws the chat this far right of its own origin, before scaling. */
    private static final float CHAT_ORIGIN_X = 4;
    private static @Nullable IntSupplier reserved;

    private ChatHud() {}

    /**
     * Keeps room for a widget {@code height} GUI pixels tall under the closed chat's messages,
     * asked every frame (0 for none); the chat style adds its own gap above it. The chat slides up
     * and back down smoothly. Only while chat is closed: open chat reaches down to the input bar
     * as always. One mod at a time; null to stop.
     */
    public static void reserveBelowMessages(@Nullable IntSupplier height) {
        reserved = height;
    }

    /** How far the closed chat's messages move up now, in GUI pixels: the widget and the style's gap. */
    public static int reserved() {
        IntSupplier r = reserved;
        int h = r == null ? 0 : Math.max(0, r.getAsInt());
        if (h == 0) return 0;
        return h + Math.round(Design.current().separateGap() * ChatLayoutState.scale());
    }

    /**
     * Where the widget goes, in GUI coordinates: lined up with messages from other players in the
     * current chat style, its bottom where the closed chat's newest message ends. {@code scale} is
     * the chat's: draw the widget that much larger to match the messages.
     */
    public record Slot(float x, float bottom, float scale) {}

    public static Slot slot() {
        float scale = ChatLayoutState.scale();
        int guiHeight = Minecraft.getInstance().getWindow().getGuiScaledHeight();
        int bottom = net.minecraft.util.Mth.floor((guiHeight - 40) / scale);
        return new Slot((CHAT_ORIGIN_X + Design.current().pinnedX()) * scale, bottom * scale, scale);
    }
}
