package dev.rtmkrptn.modernchat.render;

import dev.rtmkrptn.modernchat.design.Design;
import dev.rtmkrptn.modernchat.design.Look;

import dev.rtmkrptn.modernchat.ModernChatClient;
import dev.rtmkrptn.modernchat.chat.ChatMessages;
import dev.rtmkrptn.modernchat.config.ModernChatConfig;
import dev.rtmkrptn.modernchat.emoji.ColorEmoji;
import dev.rtmkrptn.modernchat.media.MediaFetcher;
import dev.rtmkrptn.modernchat.media.MediaRef;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * A link preview card for a web page, as in messengers: an accent bar down the left, the site's
 * name, the page title, a few lines of its description and its preview picture. Drawn under the
 * link, in the look of the chat style: a Discord-like embed for Classic, an inset panel for
 * Modern, a Telegram-like preview for Messenger.
 *
 * <p>In chat the card is cut into chat-line bands like a picture ({@link MediaSpacer}); each band
 * draws the part of the card inside it, so scrolling, fading and clipping work as for any line.
 */
public final class LinkCard {
    public static final int MAX_W = 240;
    private static final int MAX_IMAGE_H = 135;
    private static final int PAD = 4;
    private static final int BAR = 2;
    private static final int GAP = 5;
    private static final int RIGHT = 5;
    private static final int ROW = 10;
    private static final int TITLE_LINES = 2;
    private static final int DESC_LINES = 3;

    /** Text rows are relative to the card's top-left; so is the picture. */
    public record Layout(int width, int height, List<Row> rows, int imageX, int imageY, int imageW, int imageH) {
    }

    public record Row(FormattedCharSequence text, int y, Part part) {
    }

    public enum Part { SITE, TITLE, DESCRIPTION }

    private record Key(MediaRef ref, int maxWidth, Look look, boolean color, int w, int h, MediaFetcher.@Nullable PageInfo page) {
    }

    private record Cached(Key key, Layout layout) {
    }

    private static final Map<MediaRef, Cached> CACHE = new com.google.common.collect.MapMaker().weakKeys().makeMap();

    private LinkCard() {
    }

    /** Whether this ref shows as a card (a loaded web page) rather than a picture. */
    public static boolean isCard(MediaRef ref) {
        return ref.hasContent() && ref.fromPage();
    }

    public static Layout layout(MediaRef ref, int maxWidth) {
        Key key = new Key(ref, maxWidth, Design.current().look(), ColorEmoji.enabled(), ref.displayWidth(), ref.displayHeight(), ref.page());
        Cached cached = CACHE.get(ref);
        if (cached != null && cached.key().equals(key)) return cached.layout();
        Layout layout = compute(ref, maxWidth);
        CACHE.put(ref, new Cached(key, layout));
        return layout;
    }

    private static Layout compute(MediaRef ref, int maxWidth) {
        Font font = Minecraft.getInstance().font;
        int available = Math.max(80, Math.min(maxWidth, MAX_W));
        int textX = BAR + GAP;
        int textW = available - textX - RIGHT;
        MediaFetcher.PageInfo page = ref.page();
        String site = page != null && page.site() != null ? page.site() : host(ref);
        boolean boldTitle = Design.current().linkPalette(false).boldTitle();

        List<Row> rows = new ArrayList<>();
        int y = PAD;
        int contentW = 0;
        for (FormattedCharSequence line : wrap(font, site, Style.EMPTY.withBold(boldTitle), textW, 1)) {
            rows.add(new Row(line, y, Part.SITE));
            contentW = Math.max(contentW, font.width(line));
            y += ROW;
        }
        if (page != null && page.title() != null) {
            for (FormattedCharSequence line : wrap(font, page.title(), Style.EMPTY.withBold(boldTitle), textW, TITLE_LINES)) {
                rows.add(new Row(line, y, Part.TITLE));
                contentW = Math.max(contentW, font.width(line));
                y += ROW;
            }
        }
        if (page != null && page.description() != null) {
            for (FormattedCharSequence line : wrap(font, page.description(), Style.EMPTY, textW, DESC_LINES)) {
                rows.add(new Row(line, y, Part.DESCRIPTION));
                contentW = Math.max(contentW, font.width(line));
                y += ROW;
            }
        }
        int iw = 0, ih = 0, iy = 0;
        if (ref.displayHeight() > 0 && ref.displayWidth() > 0) {
            float scale = Math.min(1f, Math.min(textW / (float) ref.displayWidth(), MAX_IMAGE_H / (float) ref.displayHeight()));
            iw = Math.max(1, Math.round(ref.displayWidth() * scale));
            ih = Math.max(1, Math.round(ref.displayHeight() * scale));
            if (!rows.isEmpty()) y += 2;
            iy = y;
            y += ih;
            contentW = Math.max(contentW, iw);
        } else {
            y -= ROW - 9; // no picture: the last text row needs no line gap below
        }
        y += PAD;
        return new Layout(textX + contentW + RIGHT, y, rows, textX, iy, iw, ih);
    }

    private static String host(MediaRef ref) {
        String host = ref.uri.getHost() == null ? "" : ref.uri.getHost();
        return host.startsWith("www.") ? host.substring(4) : host;
    }

    /** Up to {@code max} lines of {@code text}; a cut-off last line ends in an ellipsis. */
    private static List<FormattedCharSequence> wrap(Font font, String text, Style style, int width, int max) {
        Component c = ColorEmoji.enabled() ? ColorEmoji.text(text, style) : Component.literal(text).withStyle(style);
        int ell = font.width(Component.literal("…").withStyle(style));
        List<FormattedCharSequence> lines = font.split(c, Math.max(10, width - ell));
        if (lines.size() <= max) return lines;
        List<FormattedCharSequence> out = new ArrayList<>(lines.subList(0, max));
        out.set(max - 1, FormattedCharSequence.composite(out.get(max - 1),
                Component.literal("…").withStyle(style).getVisualOrderText()));
        return out;
    }

    /** Draws one chat-line band of the card: the part of it between bandTop and the band's bottom. */
    public static void drawBand(MediaSpacer spacer, int messageY, float alpha, @Nullable Component message) {
        GuiGraphicsExtractor g = ChatRenderState.graphics();
        if (g == null || alpha <= 0.01f) return;
        Minecraft mc = Minecraft.getInstance();
        int bandHeight = ModernChatClient.chatEntryHeight(mc);
        int bandTop = messageY + ModernChatClient.chatEntryBottomToMessageY(mc) - bandHeight;
        int cardTop = bandTop - spacer.band() * bandHeight;
        MediaRef ref = spacer.ref();
        Layout layout = layout(ref, spacer.maxWidth());
        int bottom = Math.min(bandTop + bandHeight, cardTop + layout.height());
        if (bottom > bandTop) ChatRenderState.recordPicture(g, spacer.x(), bandTop, spacer.x() + layout.width(), bottom, spacer.link());
        boolean own = message != null && ChatMessages.isOwn(message);
        draw(g, ref, layout, spacer.x(), cardTop, bandTop, bandTop + bandHeight, alpha, own, false);
    }

    /** Draws the whole card at once, its top at {@code top} (see ChatMediaRenderer.drawWhole). */
    public static void drawWhole(GuiGraphicsExtractor g, MediaSpacer spacer, int top, float alpha, @Nullable Component message) {
        MediaRef ref = spacer.ref();
        Layout layout = layout(ref, spacer.maxWidth());
        ChatRenderState.recordPicture(g, spacer.x(), top, spacer.x() + layout.width(), top + layout.height(), spacer.link());
        boolean own = message != null && ChatMessages.isOwn(message);
        draw(g, ref, layout, spacer.x(), top, top, top + layout.height(), alpha, own, false);
    }

    /**
     * Draws the card with its top-left at (x, top), only what lies between clipTop and
     * clipBottom. {@code opaque}: a solid background (for the hover popup, over other text).
     */
    public static void draw(GuiGraphicsExtractor g, MediaRef ref, Layout layout, int x, int top, int clipTop, int clipBottom,
                            float alpha, boolean own, boolean opaque) {
        dev.rtmkrptn.modernchat.design.component.LinkPalette p = Design.current().linkPalette(own);
        int w = layout.width(), h = layout.height();
        int bgAlpha = Math.round(alpha * (opaque ? 255 : p.backgroundAlpha()));
        int bg = ARGB.color(bgAlpha, p.background());
        int bar = ARGB.color(Math.round(alpha * 255), p.bar());
        int r = p.rounded() ? 1 : 0;
        // Background with its corners cut; the bar down the left edge.
        fill(g, x + r, top, x + w - r, top + r, bg, clipTop, clipBottom);
        fill(g, x, top + r, x + w, top + h - r, bg, clipTop, clipBottom);
        fill(g, x + r, top + h - r, x + w - r, top + h, bg, clipTop, clipBottom);
        fill(g, x, top + r, x + BAR, top + h - r, bar, clipTop, clipBottom);

        Font font = Minecraft.getInstance().font;
        int textAlpha = Math.round(alpha * 255);
        for (Row row : layout.rows()) {
            int ry = top + row.y();
            if (ry + 9 <= clipTop || ry >= clipBottom) continue;
            int rgb = switch (row.part()) {
                case SITE -> p.site();
                case TITLE -> p.title();
                case DESCRIPTION -> p.description();
            };
            // A row across two chat lines is drawn by both, each only its own part of it: the
            // other line's background would otherwise cover what spilled over.
            boolean split = ry < clipTop || ry + 9 > clipBottom;
            if (split) g.enableScissor(x, clipTop, x + w, clipBottom);
            g.text(font, row.text(), x + layout.imageX(), ry, ARGB.color(textAlpha, rgb), false);
            if (split) g.disableScissor();
        }
        if (layout.imageH() > 0) drawImage(g, ref, layout, x, top, clipTop, clipBottom, alpha);
    }

    private static void drawImage(GuiGraphicsExtractor g, MediaRef ref, Layout layout, int x, int top,
                                  int clipTop, int clipBottom, float alpha) {
        int iy0 = top + layout.imageY();
        int from = Math.max(iy0, clipTop), to = Math.min(iy0 + layout.imageH(), clipBottom);
        if (to <= from) return;
        int ix = x + layout.imageX();
        if (ref.state() == MediaRef.State.EVICTED) {
            dev.rtmkrptn.modernchat.media.MediaRegistry.requestLoad(ref);
        }
        MediaRef.Frame frame = ref.currentFrame(ModernChatConfig.get().maxAnimatingGifs);
        if (frame == null) {
            g.fill(ix, from, ix + layout.imageW(), to, ARGB.color(Math.round(alpha * 96), 0x808080));
            return;
        }
        float texPerPixel = frame.frameHeight() / (float) layout.imageH();
        float v = frame.v() + (from - iy0) * texPerPixel;
        int srcH = Math.max(1, Math.round((to - from) * texPerPixel));
        g.blit(dev.rtmkrptn.modernchat.compat.Mc.GUI_TEXTURED, frame.texture(), ix, from, frame.u(), v, layout.imageW(), to - from,
                frame.frameWidth(), srcH, frame.textureWidth(), frame.textureHeight(), ARGB.white(alpha));
    }

    private static void fill(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int color, int clipTop, int clipBottom) {
        int a = Math.max(y0, clipTop), b = Math.min(y1, clipBottom);
        if (b > a && x1 > x0) g.fill(x0, a, x1, b, color);
    }
}
