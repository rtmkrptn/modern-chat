package dev.rtmkrptn.modernchat.design.modern;

import dev.rtmkrptn.modernchat.design.DesignSystem;
import dev.rtmkrptn.modernchat.design.Look;
import dev.rtmkrptn.modernchat.design.component.Card;
import dev.rtmkrptn.modernchat.design.component.Head;
import dev.rtmkrptn.modernchat.design.component.LinkPalette;
import dev.rtmkrptn.modernchat.design.component.Opacity;
import dev.rtmkrptn.modernchat.design.component.Panel;
import dev.rtmkrptn.modernchat.design.component.Rule;
import dev.rtmkrptn.modernchat.design.component.TimeLabel;
import dev.rtmkrptn.modernchat.design.theme.Corners;
import dev.rtmkrptn.modernchat.element.LineBox;
import dev.rtmkrptn.modernchat.element.Message;
import dev.rtmkrptn.modernchat.element.SenderPlacement;
import dev.rtmkrptn.modernchat.element.SurfaceBox;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.util.ARGB;

import static dev.rtmkrptn.modernchat.design.modern.ModernTokens.*;
import static dev.rtmkrptn.modernchat.design.token.DesignTokens.*;

/**
 * Modern: every message in a pixel-art card that hugs its text; player messages with the
 * sender's head and coloured name instead of {@code <Name>}; a player's run of messages joined
 * in one card with fine dividers; the time the card started while chat is open. Your own cards
 * are tinted blue with a blue edge, everyone else's neutral with an edge in their colour.
 */
public final class ModernSystem extends DesignSystem {
    public ModernSystem() {
        super(Look.MODERN, TABLE, ANIMATIONS);
    }

    @Override
    public boolean restyles() {
        return true;
    }

    /** Text start for player messages: past the head. */
    private int textXHeaded() {
        return px(EDGE) + px(SURFACE_PAD_X) + px(HEAD) + px(HEAD_TO_TEXT);
    }

    private int textXPlain() {
        return px(EDGE) + px(SURFACE_PAD_X);
    }

    // ---- layout -----------------------------------------------------------------------------

    @Override
    public int pinnedX() {
        return px(EDGE);
    }

    @Override
    public int padY() {
        return px(SURFACE_PAD_Y);
    }

    @Override
    public int wrapInset(Message message) {
        return textX(message) - px(EDGE);
    }

    /** A message joined to the one above leaves out the name they share. */
    @Override
    public SenderPlacement senderPlacement(Message message) {
        return message.joinedAbove() ? SenderPlacement.NONE : SenderPlacement.INLINE;
    }

    /** Past the head for player messages. */
    @Override
    public int textX(Message message) {
        return message.sender() != null ? textXHeaded() : textXPlain();
    }

    @Override
    protected int messageGap(boolean sameRun) {
        return sameRun ? px(GAP_IN_RUN) : px(GAP_BETWEEN) + 2 * px(SURFACE_PAD_Y);
    }

    /** Width the card's time needs after its first line, or 0 when it isn't shown (chat closed, no room). */
    private int timeSpan(Message message, Font font) {
        if (!message.scene().chatOpen() || message.run() == null || message.timing() == null) return 0;
        int span = message.run().firstLineWidth() + px(TIME_GAP) + font.width(message.timing().runTime());
        int room = message.scene().chatWidth() - textXHeaded();
        return span <= room ? span : 0;
    }

    /** The card's text width, the same on every row: its widest message, and the time. */
    private int cardWidth(Message message, int fallback, Font font) {
        if (message.shape() == null) return fallback;
        if (message.run() == null) return message.shape().widest();
        return Math.max(Math.max(message.shape().widest(), message.run().widest()), timeSpan(message, font));
    }

    // ---- surfaces ---------------------------------------------------------------------------

    @Override
    protected void surface(ChatComponent.ChatGraphicsAccess access, Message message, SurfaceBox box) {
        float a = number(SURFACE_OPACITY) * box.alpha();
        if (a <= Opacity.INVISIBLE) return;
        Font font = Minecraft.getInstance().font;
        int textX = textX(message);
        int lineX = box.lineX();
        boolean own = message.own();
        int padX = px(SURFACE_PAD_X), padY = px(SURFACE_PAD_Y), gapInRun = px(GAP_IN_RUN);

        int width = cardWidth(message, box.fallbackWidth(), font);
        int left = px(EDGE) - lineX;
        int right = Math.min(box.chatWidth() + px(PAST_CHAT), textX + width + padX) - lineX;

        // Rounded top and padding only where the card starts; a joined message continues the card
        // from the one above, and one with a newer message joined below runs on through the divider.
        // Where the messages above in the card have faded out, this is the top of what is left.
        boolean cardTop = box.first() && (!message.joinedAbove() || !box.aboveShown());
        boolean cardBottom = box.last() && !message.joinedBelow();
        int y0 = cardTop ? box.top() - padY : box.top();
        int y1 = cardBottom ? box.bottom() + padY : box.last() ? box.bottom() + gapInRun : box.bottom();
        int alphaByte = Opacity.toByte(a);
        int[] corner = Corners.of(px(ROUNDNESS));
        Card.draw(access, left, y0, right, y1, cardTop, cardBottom, corner,
                ARGB.color(alphaByte, own ? px(OWN_SURFACE) : px(SURFACE)));

        if (box.last() && !cardBottom) {
            // Divider to the next message in the card, from the text start, centred in the gap.
            Rule.horizontal(access, textX - lineX, right - padX, box.bottom() + gapInRun / 2f, px(DIVIDER_WIDTH),
                    ARGB.color(alphaByte, own ? px(OWN_DIVIDER) : px(DIVIDER)));
        }
        if (message.sender() != null) {
            // The edge bar: the sender's colour, or the accent and wider on your own; clear of the corners.
            int inset = corner.length == 0 ? 0 : corner[0];
            int bar = ARGB.color(Math.round(box.alpha() * (own ? Opacity.SOLID : px(BAR_OPACITY))),
                    own ? px(ACCENT) : message.sender().accent());
            Rule.vertical(access, left, y0, y1, cardTop ? inset : 0, cardBottom ? inset : 0, own ? px(OWN_BAR) : px(BAR), bar);
        }
    }

    /** The head beside a card's first line, and the time at its right while chat is open. */
    @Override
    protected void decorations(GuiGraphicsExtractor g, Message message, LineBox line) {
        if (message.shape() == null || message.run() == null || message.timing() == null || !line.first()) return;
        int textX = textX(message);
        if (message.sender() != null && !message.joinedAbove()) {
            Head.draw(g, message.sender(), px(EDGE) + px(SURFACE_PAD_X) - textX, line.textY(), px(HEAD), line.alpha());
        }
        Font font = Minecraft.getInstance().font;
        if (message.run().first() && timeSpan(message, font) > 0) {
            String time = message.timing().time();
            int x = Math.max(message.shape().firstLineWidth() + px(TIME_GAP), message.shape().widest() - font.width(time));
            TimeLabel.plain(g, font, time, x, line.textY(), message.own() ? px(OWN_TIME) : px(TIME), line.alpha());
        }
    }

    @Override
    public LinkPalette linkPalette(boolean own) {
        return own ? OWN_LINK : LINK;
    }

    @Override
    public int drawPreviewPanel(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1) {
        int[] corner = Corners.of(px(ROUNDNESS));
        Panel.pixel(g, x0, y0, x1, y1, corner, PREVIEW_BORDER, 0);
        Panel.pixel(g, x0, y0, x1, y1, corner, PREVIEW_FILL, 1);
        return PREVIEW_HOST;
    }
}
