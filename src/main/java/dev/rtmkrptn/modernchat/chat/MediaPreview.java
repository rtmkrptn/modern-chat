package dev.rtmkrptn.modernchat.chat;

import dev.rtmkrptn.modernchat.design.Design;

import dev.rtmkrptn.modernchat.Lang;
import dev.rtmkrptn.modernchat.config.ModernChatConfig;
import dev.rtmkrptn.modernchat.media.MediaFetcher;
import dev.rtmkrptn.modernchat.media.MediaRef;
import dev.rtmkrptn.modernchat.media.MediaRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Style;
import org.jspecify.annotations.Nullable;

import java.net.URI;

/**
 * The "on hover" picture mode: while the mouse is over a link in open chat, the picture behind
 * it (or the page's preview picture) shows in a small popup above the cursor. Nothing is fetched
 * until a link is hovered. The popup is drawn in the chat style's own look: a vanilla tooltip
 * for Classic, a pixel-art card for Modern, a pixel-art bubble for Messenger.
 */
public final class MediaPreview {
    /** Largest picture in the popup, in GUI pixels. */
    public static final int MAX_W = 160;
    public static final int MAX_H = 110;
    private static final int LOADING_W = 72;
    private static final int LOADING_H = 44;

    private static @Nullable URI shown;

    private MediaPreview() {
    }

    public static boolean enabled() {
        ModernChatConfig c = ModernChatConfig.get();
        return "hover".equals(c.mediaMode) || "hover".equals(c.webPreviewMode);
    }

    /** The link of the hover popup currently on screen, or null. For tests. */
    public static @Nullable URI shown() {
        return shown;
    }

    /** Draws the popup for the link under the mouse, if there is one. */
    public static void draw(GuiGraphicsExtractor g, Font font, int mx, int my, int screenW, int screenH) {
        shown = null;
        if (!enabled()) return;
        Minecraft mc = Minecraft.getInstance();
        if (ChatSelection.mouseDown()) return; // selecting text
        Style style = ChatSelection.styleAt(mx, my);
        if (style == null || !(style.getClickEvent() instanceof ClickEvent.OpenUrl(URI uri))) return;
        if (!MediaFetcher.isLoadableScheme(uri)) return;

        MediaRef ref = MediaRegistry.register(uri);
        if (!dev.rtmkrptn.modernchat.media.MediaLinks.onHover(ref)) return;
        if (ref.state() == MediaRef.State.IDLE || ref.state() == MediaRef.State.EVICTED) MediaRegistry.requestLoad(ref);

        if (dev.rtmkrptn.modernchat.render.LinkCard.isCard(ref)) {
            // A web page: its preview card, as it would show in chat, on a solid background.
            dev.rtmkrptn.modernchat.render.LinkCard.Layout card = dev.rtmkrptn.modernchat.render.LinkCard.layout(ref, dev.rtmkrptn.modernchat.render.LinkCard.MAX_W);
            int cx = Math.max(2, Math.min(mx - 10, screenW - card.width() - 2));
            int cy = my - 8 - card.height();
            if (cy < 2) cy = Math.min(screenH - card.height() - 2, my + 14);
            g.nextStratum();
            Design.current().drawCardPreviewBackdrop(g, cx - 2, cy - 2, cx + card.width() + 2, cy + card.height() + 2);
            dev.rtmkrptn.modernchat.render.LinkCard.draw(g, ref, card, cx, cy, cy, cy + card.height(), 1f, false, true);
            shown = uri;
            return;
        }
        // A page that has no preview says nothing; while loading, there is a placeholder.
        boolean picture = ref.state() == MediaRef.State.READY && ref.displayHeight() > 0;
        if (!picture && ref.state() == MediaRef.State.FAILED && !ref.likelyImage()) return;
        String note = switch (ref.state()) {
            case READY, EVICTED -> null;
            case FAILED -> ref.error();
            default -> Lang.t("emoji.loading");
        };

        int w, h;
        if (picture) {
            w = ref.displayWidth();
            h = ref.displayHeight();
            float scale = Math.min(1f, Math.min(MAX_W / (float) w, MAX_H / (float) h));
            w = Math.max(1, Math.round(w * scale));
            h = Math.max(1, Math.round(h * scale));
        } else if (ref.state() == MediaRef.State.FAILED) {
            note = note == null ? "" : font.plainSubstrByWidth(note, MAX_W + 40);
            w = font.width(note);
            h = 9;
        } else {
            w = LOADING_W;
            h = LOADING_H;
        }
        String host = uri.getHost() == null ? "" : font.plainSubstrByWidth(uri.getHost(), Math.max(w, 60));
        int pad = 4;
        int boxW = Math.max(w, font.width(host)) + 2 * pad;
        int boxH = h + pad + 2 + 9 + pad;
        int x0 = Math.max(2, Math.min(mx - 10, screenW - boxW - 2));
        int y0 = my - 8 - boxH;
        if (y0 < 2) y0 = Math.min(screenH - boxH - 2, my + 14);
        int x1 = x0 + boxW, y1 = y0 + boxH;

        g.nextStratum();
        int hostColor = Design.current().drawPreviewPanel(g, x0, y0, x1, y1);
        int px = x0 + (boxW - w) / 2, py = y0 + pad;
        if (picture) {
            MediaRef.Frame frame = ref.currentFrame(ModernChatConfig.get().maxAnimatingGifs + 1);
            if (frame != null) {
                g.blit(dev.rtmkrptn.modernchat.compat.Mc.GUI_TEXTURED, frame.texture(), px, py, frame.u(), frame.v(), w, h,
                        frame.frameWidth(), frame.frameHeight(), frame.textureWidth(), frame.textureHeight());
            }
        } else if (ref.state() == MediaRef.State.FAILED) {
            g.text(font, note, px, py, dev.rtmkrptn.modernchat.design.Chrome.ERROR, false);
        } else {
            g.fill(px, py, px + w, py + h, dev.rtmkrptn.modernchat.design.Chrome.LOADING_TILE);
            String loading = note == null ? "" : note;
            g.text(font, loading, px + (w - font.width(loading)) / 2, py + (h - 8) / 2, dev.rtmkrptn.modernchat.design.Chrome.LOADING, false);
        }
        g.text(font, host, x0 + pad, y1 - pad - 9, hostColor, false);
        shown = uri;
    }
}
