package dev.rtmkrptn.modernchat.api;

import dev.rtmkrptn.modernchat.chat.ChatLayoutState;
import dev.rtmkrptn.modernchat.design.Design;
import dev.rtmkrptn.modernchat.design.token.DesignTokens;
import net.minecraft.client.Minecraft;
import org.jspecify.annotations.Nullable;

import java.util.function.IntSupplier;

/**
 * The closed chat, the messages on the game screen while chat is not open. A mod can keep space
 * free under its newest message for a widget of its own there; the messages then sit above it.
 * Where the widget goes is the current chat style's to say: {@link #slot()}.
 */
public final class ChatHud {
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
        int h = Math.max(r == null ? 0 : r.getAsInt(), dev.rtmkrptn.modernchat.module.stage.MediaStage.dockHeight());
        if (h == 0) return 0;
        return h + Math.round(Design.current().separateGap() * ChatLayoutState.scale());
    }

    /**
     * Where the widget goes, in GUI coordinates: lined up with messages from other players in the
     * current chat style, its bottom where the closed chat's newest message ends. {@code scale} is
     * the chat's: draw the widget that much larger to match the messages.
     */
    public record Slot(float x, float bottom, float scale) {}

    /**
     * As {@link #slot()}, but in the column where open chat last showed {@code media} (a link of
     * a registered scheme): your own messages on the right in some styles, others' on the left.
     * The widget then stays where the player saw it. Falls back to {@link #slot()}.
     */
    public static Slot slot(java.net.@Nullable URI media) {
        Slot base = slot();
        if (media == null) return base;
        dev.rtmkrptn.modernchat.media.MediaRef ref = dev.rtmkrptn.modernchat.media.MediaRegistry.find(media);
        float x = ref == null ? Float.NaN : ref.shownX();
        return Float.isNaN(x) ? base : new Slot(x, base.bottom(), base.scale());
    }

    public static Slot slot() {
        float scale = ChatLayoutState.scale();
        int guiHeight = Minecraft.getInstance().getWindow().getGuiScaledHeight();
        var design = Design.current();
        int bottom = net.minecraft.util.Mth.floor((guiHeight - design.value(DesignTokens.VANILLA_CHAT_BOTTOM)) / scale);
        return new Slot((design.value(DesignTokens.CHAT_ORIGIN_X) + design.pinnedX()) * scale, bottom * scale, scale);
    }

    /**
     * Where {@code media} (a link of a registered scheme) is now: in the chat, kept under the
     * closed chat (DOCK), or leaving it (AWAY); null when it is only the chat's, as any picture.
     */
    public static dev.rtmkrptn.modernchat.module.stage.MediaStage.@Nullable Place place(java.net.URI media) {
        dev.rtmkrptn.modernchat.media.MediaRef ref = dev.rtmkrptn.modernchat.media.MediaRegistry.find(media);
        return ref == null ? null : dev.rtmkrptn.modernchat.module.stage.MediaStage.place(ref);
    }
}
