package dev.rtmkrptn.modernchat.render;

import dev.rtmkrptn.modernchat.ModernChatClient;
import dev.rtmkrptn.modernchat.config.ModernChatConfig;
import dev.rtmkrptn.modernchat.media.MediaRef;
import dev.rtmkrptn.modernchat.media.MediaRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.ARGB;

/**
 * Draws one band of an inline image, called from the chat line hook with vanilla's own line
 * position and fade. Only lines vanilla actually draws reach this, so off-screen media costs
 * nothing, and GIFs off screen do not animate.
 */
public final class ChatMediaRenderer {
    private ChatMediaRenderer() {
    }

    /**
     * @param messageY the y vanilla passed to {@code handleMessage} for this line
     * @param alpha    vanilla's text opacity for this line, already faded
     */
    public static void drawBand(MediaSpacer spacer, int messageY, float alpha, net.minecraft.network.chat.@org.jspecify.annotations.Nullable Component message) {
        if (spacer.card()) {
            LinkCard.drawBand(spacer, messageY, alpha, message);
            return;
        }
        GuiGraphicsExtractor g = ChatRenderState.graphics();
        if (g == null || alpha <= 0.01f) return;

        Minecraft mc = Minecraft.getInstance();
        int bandHeight = ModernChatClient.chatEntryHeight(mc);
        int bandTop = messageY + ModernChatClient.chatEntryBottomToMessageY(mc) - bandHeight;

        int drawW = spacer.drawWidth();
        int drawH = spacer.drawHeight();
        int offset = spacer.band() * bandHeight;
        int h = Math.min(bandHeight, drawH - offset);
        if (h <= 0) return;

        MediaRef ref = spacer.ref();
        if (ref.state() == MediaRef.State.READY || ref.state() == MediaRef.State.EVICTED || ref.state() == MediaRef.State.LOADING) {
            ChatRenderState.recordPicture(g, spacer.x(), bandTop, spacer.x() + drawW, bandTop + h, spacer.link());
        }
        switch (ref.state()) {
            case READY -> blitBand(g, ref, spacer.x(), bandTop, offset, drawW, drawH, h, alpha);
            case EVICTED -> {
                // Texture was dropped for memory; it is back on screen, so fetch it again.
                MediaRegistry.requestLoad(ref);
                placeholder(g, spacer.x(), bandTop, drawW, h, alpha);
            }
            case LOADING -> placeholder(g, spacer.x(), bandTop, drawW, h, alpha);
            default -> { }
        }
    }

    /**
     * Draws the whole picture (or link card) at once, from its top line: {@code messageY} is the
     * y vanilla passed for the line holding band 0. One draw, so a fading picture has no seams.
     */
    public static void drawWhole(MediaSpacer spacer, int messageY, float alpha,
                                 net.minecraft.network.chat.@org.jspecify.annotations.Nullable Component message) {
        GuiGraphicsExtractor g = ChatRenderState.graphics();
        if (g == null || alpha <= 0.01f) return;
        Minecraft mc = Minecraft.getInstance();
        int top = messageY + ModernChatClient.chatEntryBottomToMessageY(mc) - ModernChatClient.chatEntryHeight(mc);
        if (spacer.card()) {
            LinkCard.drawWhole(g, spacer, top, alpha, message);
            return;
        }
        int x = spacer.x(), w = spacer.drawWidth(), h = spacer.drawHeight();
        MediaRef ref = spacer.ref();
        switch (ref.state()) {
            case READY -> {
                ChatRenderState.recordPicture(g, x, top, x + w, top + h, spacer.link());
                MediaRef.Frame frame = ref.currentFrame(ModernChatConfig.get().maxAnimatingGifs);
                if (frame != null) {
                    g.blit(dev.rtmkrptn.modernchat.compat.Mc.GUI_TEXTURED, frame.texture(), x, top, frame.u(), frame.v(), w, h,
                            frame.frameWidth(), frame.frameHeight(), frame.textureWidth(), frame.textureHeight(),
                            ARGB.white(alpha));
                }
            }
            case EVICTED -> {
                ChatRenderState.recordPicture(g, x, top, x + w, top + h, spacer.link());
                MediaRegistry.requestLoad(ref);
                placeholder(g, x, top, w, h, alpha);
            }
            case LOADING -> {
                ChatRenderState.recordPicture(g, x, top, x + w, top + h, spacer.link());
                placeholder(g, x, top, w, h, alpha);
            }
            default -> { }
        }
    }

    private static void blitBand(GuiGraphicsExtractor g, MediaRef ref, int x, int bandTop, int offset,
                                 int drawW, int drawH, int h, float alpha) {
        MediaRef.Frame frame = ref.currentFrame(ModernChatConfig.get().maxAnimatingGifs);
        if (frame == null) return;

        // Map the destination band back to texture pixels. Exact when the image is not shrunk.
        float texPerPixel = frame.frameHeight() / (float) drawH;
        float v = frame.v() + offset * texPerPixel;
        int srcH = Math.max(1, Math.round(h * texPerPixel));
        g.blit(dev.rtmkrptn.modernchat.compat.Mc.GUI_TEXTURED, frame.texture(),
                x, bandTop,
                frame.u(), v,
                drawW, h,
                frame.frameWidth(), srcH,
                frame.textureWidth(), frame.textureHeight(),
                ARGB.white(alpha));
    }

    private static void placeholder(GuiGraphicsExtractor g, int x, int bandTop, int w, int h, float alpha) {
        g.fill(x, bandTop, x + w, bandTop + h, ARGB.color(Math.round(alpha * 96), 0x808080));
    }
}
