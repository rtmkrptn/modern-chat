package dev.rtmkrptn.modernchat.design;

import dev.rtmkrptn.modernchat.chat.ChatLayoutState;
import dev.rtmkrptn.modernchat.chat.ChatMessages;
import dev.rtmkrptn.modernchat.chat.view.ChatView;
import dev.rtmkrptn.modernchat.design.component.LinkPalette;
import dev.rtmkrptn.modernchat.render.ChatRenderState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.Component;

/**
 * The master class of a chat design system: everything a chat style decides, in one place.
 * Classic, Modern and Messenger each extend it with their own tokens (sizes and colours), their
 * own components and their own motion; nothing outside a system checks which style is on.
 *
 * <ul>
 *   <li><b>Layout</b>: where a message's text starts, how much narrower it wraps, the gaps
 *       between messages and the padding at the chat's top and bottom.</li>
 *   <li><b>Surfaces</b>: what is drawn behind a message (a strip, a card, a bubble) and on it
 *       (head, time).</li>
 *   <li><b>Motion</b>: how fast places open and close, fades, and the chat sliding open
 *       ({@link #motion()}).</li>
 * </ul>
 * Positions are chat-local GUI pixels; a line's x=0 is its text start once it is in place.
 */
public abstract class DesignSystem {
    private final Look look;
    private final MotionSpec motion;

    protected DesignSystem(Look look, MotionSpec motion) {
        this.look = look;
        this.motion = motion;
    }

    public final Look look() {
        return look;
    }

    /** This system's motion, at the speed (and bounce) its theme asks for. */
    public final MotionSpec motion() {
        dev.rtmkrptn.modernchat.design.theme.Theme t = dev.rtmkrptn.modernchat.design.theme.Themes.of(look);
        float bounce = dev.rtmkrptn.modernchat.design.theme.Theme.has(look, dev.rtmkrptn.modernchat.design.theme.Theme.Part.BOUNCE)
                ? t.bounce : -1;
        MotionSpec cached = tuned;
        if (cached == null || tunedSpeed != t.speed || tunedBounce != bounce) {
            cached = motion.tuned(t.speed, bounce);
            tuned = cached;
            tunedSpeed = t.speed;
            tunedBounce = bounce;
        }
        return cached;
    }

    /** The motion as designed, before the theme's speed. */
    public final MotionSpec designedMotion() {
        return motion;
    }

    private MotionSpec tuned;
    private float tunedSpeed = Float.NaN;
    private float tunedBounce = Float.NaN;

    /** Whether messages are restyled and laid out in this system's own surfaces (false: vanilla lines). */
    public abstract boolean restyles();

    /** Whether the chat screen gets this system's input bar, icons and slim scroll bar. */
    public boolean ownChrome() {
        return restyles();
    }

    // ---- layout -----------------------------------------------------------------------------

    /** Padding above a surface's first line box and below its last. */
    public int padY() {
        return 0;
    }

    /** Room kept clear above the topmost line so its surface's padding isn't cut off. */
    public final int topReserve() {
        return padY();
    }

    /** How far every line moves up so the bottom surface's padding ends where vanilla's last line did. */
    public final int bottomReserve() {
        return padY();
    }

    /** How much narrower than the chat a message's text must wrap so its surface stays inside. */
    public int wrapInset(Component content) {
        return 0;
    }

    /** The text to lay out for a message (a system may drop or move the sender's name). */
    public Component forLayout(Component content) {
        return content;
    }

    /** Where a message's text starts, chat-local. */
    public int textX(GuiMessage message) {
        return 0;
    }

    /** Where a line's own x=0 goes, chat-local: the text start, less any wrap indent. */
    public final int lineX(GuiMessage.Line line) {
        if (!restyles()) return 0;
        int x = textX(line.parent());
        ChatMessages.Layout layout = ChatMessages.layout(line.parent());
        if (layout != null && layout.firstLine() != line.content()) x -= ChatMessages.leadingSpace(line.content());
        return x;
    }

    /**
     * Extra pixels between the line {@code upper} and the line {@code lower} just below it: none
     * inside a message; between messages, {@link #messageGap}.
     */
    public final int gapBetween(GuiMessage.Line lower, GuiMessage.Line upper) {
        if (!restyles() || !upper.endOfEntry() || lower.parent() == upper.parent()) return 0;
        ChatMessages.Meta below = ChatMessages.meta(lower.parent().content());
        ChatMessages.Meta above = ChatMessages.meta(upper.parent().content());
        boolean sameRun = below != null && above != null && below.stacked() && below.group() == above.group();
        return messageGap(sameRun);
    }

    /**
     * Where something kept under the closed chat lines up, chat-local: the left edge of messages
     * from other players. Another mod's widget there (a playing video message) sits in this column.
     */
    public int pinnedX() {
        return 0;
    }

    /** Space between separate messages, also kept between the closed chat and a widget under it. */
    public final int separateGap() {
        return restyles() ? messageGap(false) : 0;
    }

    /** Space between two messages' line boxes: of one card or run ({@code sameRun}), or separate. */
    protected int messageGap(boolean sameRun) {
        return 0;
    }

    /** Width of the time shown inside a message's surface, or 0. */
    public int timeWidth(Component content) {
        return 0;
    }

    /** Gap between the end of a message's last line and its time. */
    public int timeGap() {
        return 0;
    }

    /** The inside width a message's surface needs: its widest line, and room for its time. */
    public int contentWidth(Component content, int maxWidth, int lastWidth, boolean lastIsPicture, boolean timeRow) {
        return maxWidth;
    }

    // ---- motion -----------------------------------------------------------------------------

    /**
     * How a message is posed on its way in or out. {@code enter} goes from 0 (just arrived) to 1
     * along {@link MotionSpec#enter} (a spring may pass 1 a little); {@code leave} from 0 to 1 as
     * it times out of the closed chat. At enter 1, leave 0 it must be {@link MessagePose#REST}.
     */
    public MessagePose messagePose(GuiMessage message, float enter, float leave) {
        return MessagePose.REST;
    }

    // ---- surfaces ---------------------------------------------------------------------------

    /**
     * A whole message's surface at once. {@code line} is its bottom line, and the pose is moved
     * for it (x=0 at its text start); {@code top} and {@code bottom} span all its line boxes.
     */
    public final void drawMessage(ChatComponent.ChatGraphicsAccess access, int top, int bottom, int chatWidth,
                                  float backgroundOpacity, GuiMessage.Line line, float alpha) {
        ChatMessages.Layout layout = ChatMessages.layout(line.parent());
        int fallback = layout != null ? layout.maxWidth() : Minecraft.getInstance().font.width(line.content());
        drawSurface(access, top, bottom, chatWidth, backgroundOpacity, line, true, true, fallback, alpha);
    }

    /** One line's slice of its message's surface (the line-by-line path); {@code top}/{@code bottom} are its box. */
    public final void drawSlice(ChatComponent.ChatGraphicsAccess access, int top, int bottom, int chatWidth,
                                float backgroundOpacity, GuiMessage.Line line, float alpha) {
        ChatMessages.Layout layout = ChatMessages.layout(line.parent());
        boolean first = layout != null && layout.firstLine() == line.content();
        int fallback = Minecraft.getInstance().font.width(line.content());
        drawSurface(access, top, bottom, chatWidth, backgroundOpacity, line, first, line.endOfEntry(), fallback, alpha);
    }

    /**
     * Draws what goes behind a message, or part of it. {@code first}/{@code last}: whether this
     * reaches the message's first or last line; {@code fallbackWidth}: its text width if not laid out.
     */
    protected abstract void drawSurface(ChatComponent.ChatGraphicsAccess access, int top, int bottom, int chatWidth,
                                        float backgroundOpacity, GuiMessage.Line line, boolean first, boolean last,
                                        int fallbackWidth, float alpha);

    /** Draws what goes on top of a line (head, time); {@code messageY} is the text y vanilla used. */
    public final void drawLineExtras(GuiMessage.Line line, int messageY, float alpha) {
        GuiGraphicsExtractor g = ChatRenderState.graphics();
        if (g == null || alpha <= 0.01f || !restyles()) return;
        drawExtras(g, line, messageY, alpha);
    }

    protected void drawExtras(GuiGraphicsExtractor g, GuiMessage.Line line, int messageY, float alpha) {
    }

    /** Colours of a link preview card. */
    public abstract LinkPalette linkPalette(boolean own);

    /** Draws the hover popup's panel behind a picture; returns the colour of the site name under it. */
    public abstract int drawPreviewPanel(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1);

    /** Behind a link card shown in the hover popup (the card has its own background). */
    public void drawCardPreviewBackdrop(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1) {
    }

    /**
     * Whether the message above (older than) {@code line}'s still shows: false once it has faded
     * out, so a card continued from it draws its own top.
     */
    protected static boolean shownAbove(GuiMessage.Line line) {
        return ChatView.active() ? ChatView.shownAbove(line) : ChatLayoutState.shownAbove(line);
    }
}
