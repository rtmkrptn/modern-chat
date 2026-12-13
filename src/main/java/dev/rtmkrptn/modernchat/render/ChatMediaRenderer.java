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
            case READY -> {
                if (ref.external() && spacer.band() == 0) noteShown(g, ref, spacer.x(), bandTop);
                // Media the stage may keep elsewhere: the chat gives its place, and draws it only
                // while the stage has it here.
                boolean chatDraws = !ref.external() || (spacer.band() == 0
                        ? dev.rtmkrptn.modernchat.module.stage.MediaStage.chatAnchor(g, ref, ref.message(), spacer.x(), bandTop, drawW, drawH, alpha)
                        : dev.rtmkrptn.modernchat.module.stage.MediaStage.chatDraws(ref));
                if (!chatDraws) return;
                pictureBand(g, ref, spacer.x(), bandTop, offset, drawW, drawH, h, alpha);
                // Over the whole picture, from its top band: the chat draws its lines bottom up,
                // so the bands below are already there.
                if (spacer.band() == 0) overlays(g, ref, spacer.x(), bandTop, drawW, drawH, alpha);
            }
            case EVICTED -> {
                // Texture was dropped for memory; it is back on screen, so fetch it again.
                MediaRegistry.requestLoad(ref);
                loadingBand(g, ref, spacer.x(), bandTop, offset, drawW, drawH, h, alpha);
            }
            case LOADING -> loadingBand(g, ref, spacer.x(), bandTop, offset, drawW, drawH, h, alpha);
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
                if (ref.external()) noteShown(g, ref, x, top);
                ChatRenderState.recordPicture(g, x, top, x + w, top + h, spacer.link());
                if (ref.external() && !dev.rtmkrptn.modernchat.module.stage.MediaStage.chatAnchor(g, ref, ref.message(), x, top, w, h, alpha)) return;
                MediaRef.Frame frame = ref.currentFrame(ModernChatConfig.get().maxAnimatingGifs);
                if (frame != null) {
                    dev.rtmkrptn.modernchat.design.Design.current().drawMediaPicture(g, ref.element(), frame.picture(), x, top, w, h, alpha);
                    overlays(g, ref, x, top, w, h, alpha);
                }
            }
            case EVICTED -> {
                ChatRenderState.recordPicture(g, x, top, x + w, top + h, spacer.link());
                MediaRegistry.requestLoad(ref);
                dev.rtmkrptn.modernchat.design.Design.current().drawMediaLoading(g, ref.element(), x, top, w, h, alpha);
            }
            case LOADING -> {
                ChatRenderState.recordPicture(g, x, top, x + w, top + h, spacer.link());
                dev.rtmkrptn.modernchat.design.Design.current().drawMediaLoading(g, ref.element(), x, top, w, h, alpha);
            }
            default -> { }
        }
    }

    /**
     * Where another mod's media sits in open chat, so a widget showing it under the closed chat
     * goes in the same column (see ChatHud.slot(URI)). Open chat only: there it is at rest,
     * not drifting out as it times out.
     */
    private static void noteShown(GuiGraphicsExtractor g, MediaRef ref, int x, int y) {
        if (dev.rtmkrptn.modernchat.chat.ChatMessages.chatOpen()) ref.noteShownAt(g, x, y);
    }

    /** What is shown over media (a GIF's label, a video's progress), drawn by the chat style. */
    private static void overlays(GuiGraphicsExtractor g, MediaRef ref, int x, int y, int w, int h, float alpha) {
        dev.rtmkrptn.modernchat.design.Design.current().drawMediaOverlays(g, ref.element(), x, y, w, h, alpha);
    }

    /** One band of a picture: the whole picture, as the style draws it, cut to this band. */
    private static void pictureBand(GuiGraphicsExtractor g, MediaRef ref, int x, int bandTop, int offset,
                                    int drawW, int drawH, int h, float alpha) {
        MediaRef.Frame frame = ref.currentFrame(ModernChatConfig.get().maxAnimatingGifs);
        if (frame == null) return;
        g.enableScissor(x, bandTop, x + drawW, bandTop + h);
        dev.rtmkrptn.modernchat.design.Design.current().drawMediaPicture(g, ref.element(), frame.picture(), x, bandTop - offset, drawW, drawH, alpha);
        g.disableScissor();
    }

    /** One band of the place loading media holds: the whole shape, cut to this band. */
    private static void loadingBand(GuiGraphicsExtractor g, MediaRef ref, int x, int bandTop, int offset,
                                    int drawW, int drawH, int h, float alpha) {
        g.enableScissor(x, bandTop, x + drawW, bandTop + h);
        dev.rtmkrptn.modernchat.design.Design.current().drawMediaLoading(g, ref.element(), x, bandTop - offset, drawW, drawH, alpha);
        g.disableScissor();
    }
}
