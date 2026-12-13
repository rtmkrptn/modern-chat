package dev.rtmkrptn.modernchat.design.modern;

import dev.rtmkrptn.modernchat.chat.ChatMessages;
import dev.rtmkrptn.modernchat.design.DesignSystem;
import dev.rtmkrptn.modernchat.design.Look;
import dev.rtmkrptn.modernchat.design.component.Card;
import dev.rtmkrptn.modernchat.design.component.Head;
import dev.rtmkrptn.modernchat.design.component.LinkPalette;
import dev.rtmkrptn.modernchat.design.component.Panel;
import dev.rtmkrptn.modernchat.design.component.Rule;
import dev.rtmkrptn.modernchat.design.component.TimeLabel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.ARGB;

import dev.rtmkrptn.modernchat.design.theme.Corners;
import dev.rtmkrptn.modernchat.design.theme.Theme;
import dev.rtmkrptn.modernchat.design.theme.Themes;

import java.util.List;

import static dev.rtmkrptn.modernchat.design.Space.*;
import static dev.rtmkrptn.modernchat.design.modern.ModernTokens.*;

/**
 * Modern: every message in a pixel-art card that hugs its text; player messages with the
 * sender's head and coloured name instead of {@code <Name>}; a player's run of messages joined
 * in one card with fine dividers; the time the card started while chat is open. Your own cards
 * are tinted blue with a blue edge, everyone else's neutral with an edge in their colour.
 */
public final class ModernSystem extends DesignSystem {
    public ModernSystem() {
        super(Look.MODERN, MOTION);
    }

    /** This style's theme: the live colours, sizes and spacing. */
    private static Theme t() {
        return Themes.of(Look.MODERN);
    }

    /** Text start for player messages: past the head. */
    private static int textXHeaded() {
        return EDGE + t().padX + HEAD + M;
    }

    private static int textXPlain() {
        return EDGE + t().padX;
    }

    @Override
    public boolean restyles() {
        return true;
    }

    // ---- layout -----------------------------------------------------------------------------

    @Override
    public int pinnedX() {
        return EDGE;
    }

    @Override
    public int padY() {
        return t().padY;
    }

    @Override
    public int wrapInset(Component content) {
        return textX(content) - EDGE;
    }

    /** A message joined to the one above leaves out the name they share. */
    @Override
    public Component forLayout(Component content) {
        ChatMessages.Meta meta = ChatMessages.meta(content);
        List<Component> parts = content.getSiblings();
        if (meta == null || meta.sender() == null || parts.size() < 3 || !meta.stacked()) return content;
        MutableComponent out = Component.empty().withStyle(content.getStyle());
        for (int i = 2; i < parts.size(); i++) out.append(parts.get(i));
        return out;
    }

    @Override
    public int textX(GuiMessage message) {
        return textX(message.content());
    }

    /** Past the head for player messages. */
    private static int textX(Component content) {
        ChatMessages.Meta meta = ChatMessages.meta(content);
        return meta != null && meta.headed() ? textXHeaded() : textXPlain();
    }

    @Override
    protected int messageGap(boolean sameRun) {
        return sameRun ? t().gapJoined : t().gapSeparate + 2 * t().padY;
    }

    /** Width the card's time needs after its first line, or 0 when it isn't shown (chat closed, no room). */
    private static int timeSpan(ChatMessages.Meta meta, Font font) {
        if (!ChatMessages.chatOpen()) return 0;
        int span = meta.group().firstLineWidth() + TIME_GAP + font.width(meta.groupTime());
        int room = ChatMessages.chatWidth() - textXHeaded();
        return span <= room ? span : 0;
    }

    /** The card's text width, the same on every row: its widest message, and the time. */
    private static int cardWidth(ChatMessages.Layout layout, ChatMessages.Meta meta, Font font) {
        return Math.max(Math.max(layout.maxWidth(), meta.group().maxWidth()), timeSpan(meta, font));
    }

    // ---- surfaces ---------------------------------------------------------------------------

    @Override
    protected void drawSurface(ChatComponent.ChatGraphicsAccess access, int top, int bottom, int chatWidth,
                               float backgroundOpacity, GuiMessage.Line line, boolean first, boolean last,
                               int fallbackWidth, float alpha) {
        float a = t().opacity * alpha;
        if (a <= 0.003f) return;
        Component content = line.parent().content();
        ChatMessages.Layout layout = ChatMessages.layout(line.parent());
        ChatMessages.Meta meta = ChatMessages.meta(content);
        Font font = Minecraft.getInstance().font;
        int textX = textX(content);
        int lineX = lineX(line);
        boolean own = ChatMessages.own(meta);

        int width = layout == null ? fallbackWidth : meta == null ? layout.maxWidth() : cardWidth(layout, meta, font);
        int left = EDGE - lineX;
        int right = Math.min(chatWidth + M, textX + width + t().padX) - lineX;

        // Rounded top and padding only where the card starts; a joined message continues the card
        // from the one above, and one with a newer message joined below runs on through the divider.
        // Where the messages above in the card have faded out, this is the top of what is left.
        boolean cardTop = first && (!ChatMessages.joinedAbove(meta) || !shownAbove(line));
        boolean cardBottom = last && !ChatMessages.joinedBelow(meta);
        int y0 = cardTop ? top - t().padY : top;
        int y1 = cardBottom ? bottom + t().padY : last ? bottom + t().gapJoined : bottom;
        int alphaByte = Math.round(a * 255);
        int[] corner = Corners.of(t().roundness);
        Card.draw(access, left, y0, right, y1, cardTop, cardBottom, corner, ARGB.color(alphaByte, own ? t().rgb(Theme.Color.OWN_SURFACE) : t().rgb(Theme.Color.SURFACE)));

        if (last && !cardBottom) {
            // Divider to the next message in the card, from the text start, centred in the gap.
            Rule.horizontal(access, textX - lineX, right - t().padX, bottom + t().gapJoined / 2f, 1,
                    ARGB.color(alphaByte, own ? t().rgb(Theme.Color.OWN_DIVIDER) : t().rgb(Theme.Color.DIVIDER)));
        }
        if (meta != null && meta.headed()) {
            // The edge bar: the sender's colour, or blue and wider on your own; clear of the corners.
            int inset = corner.length == 0 ? 0 : corner[0];
            int bar = ARGB.color(Math.round(alpha * (own ? 255 : BAR_ALPHA)), own ? t().rgb(Theme.Color.ACCENT) : meta.accent());
            Rule.vertical(access, left, y0, y1, cardTop ? inset : 0, cardBottom ? inset : 0, own ? OWN_BAR : BAR, bar);
        }
    }

    /** The head beside a card's first line, and the time at its right while chat is open. */
    @Override
    protected void drawExtras(GuiGraphicsExtractor g, GuiMessage.Line line, int messageY, float alpha) {
        Component content = line.parent().content();
        ChatMessages.Layout layout = ChatMessages.layout(line.parent());
        ChatMessages.Meta meta = ChatMessages.meta(content);
        if (layout == null || meta == null || layout.firstLine() != line.content()) return;
        int textX = textX(content);

        if (meta.headed() && !meta.stacked()) Head.draw(g, meta, EDGE + t().padX - textX, messageY, HEAD, alpha);
        Font font = Minecraft.getInstance().font;
        if (meta.index() == 0 && timeSpan(meta, font) > 0) {
            String time = meta.time();
            int x = Math.max(layout.firstLineWidth() + TIME_GAP, layout.maxWidth() - font.width(time));
            TimeLabel.plain(g, font, time, x, messageY, ChatMessages.own(meta) ? t().rgb(Theme.Color.OWN_TIME) : t().rgb(Theme.Color.TIME), alpha);
        }
    }

    @Override
    public LinkPalette linkPalette(boolean own) {
        return own ? OWN_LINK : LINK;
    }

    @Override
    public int drawPreviewPanel(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1) {
        int[] corner = Corners.of(t().roundness);
        Panel.pixel(g, x0, y0, x1, y1, corner, PREVIEW_BORDER, 0);
        Panel.pixel(g, x0, y0, x1, y1, corner, PREVIEW_FILL, 1);
        return PREVIEW_HOST;
    }
}
