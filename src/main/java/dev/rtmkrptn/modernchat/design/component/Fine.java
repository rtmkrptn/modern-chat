package dev.rtmkrptn.modernchat.design.component;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;

/**
 * The fine-pixel grid the chat's surfaces are drawn on: half a GUI pixel, so they stay pixel art,
 * just finer than the game's own pixels. Edges snap to the same screen pixels the text uses.
 */
public final class Fine {
    private Fine() {
    }

    /** Screen pixels per chat-local unit: GUI scale times chat scale. */
    public static float scale() {
        Minecraft mc = Minecraft.getInstance();
        return Math.max(1, mc.getWindow().getGuiScale()) * (float) dev.rtmkrptn.modernchat.design.theme.Themes.chatScale();
    }

    /** One fine pixel, in screen pixels, at scale {@code f}. */
    public static int pixel(float f) {
        return Math.max(1, Math.round(f / 2));
    }

    /** Runs {@code draw} with the pose in screen pixels (coordinates times {@code f}). */
    public static void inScreenPixels(ChatComponent.ChatGraphicsAccess access, float f, Runnable draw) {
        access.updatePose(m -> m.scale(1 / f, 1 / f));
        try {
            draw.run();
        } finally {
            access.updatePose(m -> m.scale(f, f));
        }
    }
}
