package dev.rtmkrptn.modernchat.design.messenger;

import dev.rtmkrptn.modernchat.design.DesignSystem;
import dev.rtmkrptn.modernchat.design.Look;
import dev.rtmkrptn.modernchat.design.component.Bubble;
import dev.rtmkrptn.modernchat.design.component.Head;
import dev.rtmkrptn.modernchat.design.component.LinkPalette;
import dev.rtmkrptn.modernchat.design.component.Opacity;
import dev.rtmkrptn.modernchat.design.component.Panel;
import dev.rtmkrptn.modernchat.design.component.TimeLabel;
import dev.rtmkrptn.modernchat.design.motion.Movement;
import dev.rtmkrptn.modernchat.design.theme.Corners;
import dev.rtmkrptn.modernchat.element.LineBox;
import dev.rtmkrptn.modernchat.element.Message;
import dev.rtmkrptn.modernchat.element.Role;
import dev.rtmkrptn.modernchat.element.SenderPlacement;
import dev.rtmkrptn.modernchat.element.SurfaceBox;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.util.ARGB;

import static dev.rtmkrptn.modernchat.design.messenger.MessengerTokens.*;
import static dev.rtmkrptn.modernchat.design.token.DesignTokens.*;

/**
 * Messenger: every message a bubble with its time in the corner; other players on the left with
 * the name on a run's first bubble and their head by its last, which has the tail; your own
 * blue, on the right. Joins, deaths and command replies are centred pills.
 */
public final class MessengerSystem extends DesignSystem {
    public MessengerSystem() {
        super(Look.MESSENGER, TABLE, ANIMATIONS);
    }

    @Override
    public boolean restyles() {
        return true;
    }

    // ---- layout -----------------------------------------------------------------------------

    @Override
    public int pinnedX() {
        return px(INCOMING_LEFT);
    }

    @Override
    public int padY() {
        return px(SURFACE_PAD_Y);
    }

    @Override
    public int wrapInset(Message message) {
        int sides = 2 * px(SURFACE_PAD_X);
        return switch (message.role()) {
            case OWN -> sides + px(TAIL) + px(SPACE_S) + px(OWN_AIR);
            case OTHER -> (px(INCOMING_LEFT) - px(EDGE)) + sides + px(INCOMING_AIR);
            case SERVER -> (px(PLAIN_LEFT) - px(EDGE)) + sides + px(PLAIN_AIR);
            case SERVICE -> sides + px(SERVICE_AIR);
        };
    }

    /** The name on its own row on the first bubble of someone else's run; none on your own. */
    @Override
    public SenderPlacement senderPlacement(Message message) {
        return message.role() == Role.OTHER && !message.joinedAbove() && hasSurface(message)
                ? SenderPlacement.ROW : SenderPlacement.NONE;
    }

    /**
     * A picture or video on its own is not put in a bubble: it is its own bubble, its corners
     * rounded, the time on it, the head beside it.
     */
    @Override
    protected boolean hasSurface(Message message) {
        return super.hasSurface(message) && !message.alone();
    }

    /** In a bubble, its padding in; without one, flush with where a bubble's side would be. */
    @Override
    public int textX(Message message) {
        if (hasSurface(message)) return bubbleLeft(message) + px(SURFACE_PAD_X);
        return bubbleLeft(message) + (message.own() ? 2 * px(SURFACE_PAD_X) : 0);
    }

    @Override
    protected int messageGap(boolean sameRun) {
        return (sameRun ? px(GAP_IN_RUN) : px(GAP_BETWEEN)) + 2 * px(SURFACE_PAD_Y);
    }

    /** Bubbles show their time in the corner (pills don't, nor a bubble under one with the same time). */
    private static boolean timed(Message message) {
        return message.timing() != null && message.role() != Role.SERVICE && !message.timing().sameAsAbove();
    }

    @Override
    public int timeWidth(Message message) {
        return timed(message) ? Minecraft.getInstance().font.width(message.timing().time()) : 0;
    }

    @Override
    public int timeGap() {
        return px(TIME_GAP);
    }

    @Override
    public int contentWidth(Message message, int widest, int lastWidth, boolean lastIsPicture, boolean timeRow) {
        int t = timeWidth(message);
        if (t <= 0) return widest;
        if (timeRow) return Math.max(widest, t);
        if (lastIsPicture) return Math.max(widest, t + px(TIME_ON_PICTURE));
        return Math.max(widest, lastWidth + px(TIME_GAP) + t);
    }

    /** Chat-local x of your own bubbles' right edge, tail included: the far right of the screen. */
    private int ownRight(Message message) {
        Integer screen = message.scene().screenRight();
        return screen == null ? message.scene().chatWidth() : screen - px(OWN_RIGHT_INSET);
    }

    private int bubbleWidth(Message message) {
        return (message.shape() != null ? message.shape().contentWidth() : 0) + 2 * px(SURFACE_PAD_X);
    }

    /** Chat-local x of a message's bubble's left edge. */
    private int bubbleLeft(Message message) {
        return switch (message.role()) {
            case OWN -> ownRight(message) - px(TAIL) - bubbleWidth(message);
            case OTHER -> px(INCOMING_LEFT);
            case SERVER -> px(PLAIN_LEFT);
            // Centred across the whole messenger area (own bubbles reach the screen's right edge).
            case SERVICE -> Math.max(px(EDGE), (px(EDGE) + ownRight(message) - bubbleWidth(message)) / 2);
        };
    }

    // ---- motion -----------------------------------------------------------------------------

    /** Pills pop around their middle. */
    @Override
    protected Movement.Subject subject(Message message) {
        return Movement.Subject.of(message.own(), bubbleLeft(message) + bubbleWidth(message) / 2f);
    }

    // ---- surfaces ---------------------------------------------------------------------------

    @Override
    protected void surface(ChatComponent.ChatGraphicsAccess access, Message message, SurfaceBox box) {
        float a = number(SURFACE_OPACITY) * box.alpha();
        if (a <= Opacity.INVISIBLE) return;
        int padX = px(SURFACE_PAD_X), padY = px(SURFACE_PAD_Y);
        Role role = message.role();

        int left = bubbleLeft(message) - box.lineX();
        int right = left + (message.shape() != null ? bubbleWidth(message) : box.fallbackWidth() + 2 * padX);
        int y0 = box.first() ? box.top() - padY : box.top();
        int y1 = box.last() ? box.bottom() + padY : box.bottom();
        int rgb = px(switch (role) {
            case OWN -> OWN_SURFACE;
            case SERVICE -> SERVICE_SURFACE;
            default -> SURFACE;
        });
        int color = ARGB.color(Opacity.toByte(role == Role.SERVICE ? number(SERVICE_OPACITY) * a : a), rgb);
        // The tail goes on the last bubble of a run, on the sender's side.
        boolean tail = box.last() && role != Role.SERVICE && !message.joinedBelow();
        Bubble.Tail side = !tail ? Bubble.Tail.NONE : role == Role.OWN ? Bubble.Tail.RIGHT : Bubble.Tail.LEFT;
        Bubble.draw(access, left, y0, right, y1, box.first(), box.last(), Corners.of(px(ROUNDNESS)), side,
                px(TAIL), number(TAIL_HEIGHT), color);
    }

    /** The head beside a run's last bubble, and the time in each bubble's corner (on a pill over a picture). */
    @Override
    protected void decorations(GuiGraphicsExtractor g, Message message, LineBox line) {
        if (!line.last() || message.shape() == null || message.timing() == null) return;
        int lineX = line.lineX();

        if (message.role() == Role.OTHER && message.sender() != null && !message.joinedBelow()) {
            // Level with the bottom of the bubble, or of the media where there is none.
            int bottom = line.boxBottom() + (hasSurface(message) ? px(SURFACE_PAD_Y) : 0);
            Head.draw(g, message.sender(), px(EDGE) - lineX, bottom - px(HEAD), px(HEAD), line.alpha());
        }
        if (!timed(message)) return;
        Font font = Minecraft.getInstance().font;
        String time = message.timing().time();
        int w = font.width(time);
        LineBox.MediaBox picture = line.media();
        if (picture != null) {
            // Over the picture's bottom-right corner, on a dark pill.
            int picBottom = line.boxBottom() - line.lineHeight() + (picture.height() - picture.band() * line.lineHeight());
            int inset = px(TIME_PILL_INSET), padX = px(TIME_PILL_PAD_X);
            int y = picBottom - font.lineHeight - inset;
            int x = picture.x() + picture.width() - w - inset - padX;
            // Rounded off as the picture under it is.
            TimeLabel.pill(g, font, time, x, y, padX, px(TIME_PILL_PAD_Y), Corners.of(px(MEDIA_ROUNDNESS)),
                    px(TIME_PILL), px(TIME_PILL_OPACITY),
                    px(TIME_ON_PICTURE_TEXT), line.alpha());
            return;
        }
        int x = textX(message) - lineX + message.shape().contentWidth() - w;
        TimeLabel.plain(g, font, time, x, line.textY(), message.own() ? px(OWN_TIME) : px(TIME), line.alpha());
    }

    @Override
    public LinkPalette linkPalette(boolean own) {
        return own ? OWN_LINK : LINK;
    }

    @Override
    public int drawPreviewPanel(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1) {
        Panel.pixel(g, x0, y0, x1, y1, Corners.of(px(ROUNDNESS)), PREVIEW_FILL, 0);
        return PREVIEW_HOST;
    }
}
