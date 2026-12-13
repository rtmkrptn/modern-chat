package dev.rtmkrptn.modernchat.design;

import dev.rtmkrptn.modernchat.chat.ChatIcons;
import dev.rtmkrptn.modernchat.design.component.LinkPalette;
import dev.rtmkrptn.modernchat.design.component.Opacity;
import dev.rtmkrptn.modernchat.design.component.Ring;
import dev.rtmkrptn.modernchat.design.component.Rounded;
import dev.rtmkrptn.modernchat.design.theme.Corners;
import dev.rtmkrptn.modernchat.design.motion.Animations;
import dev.rtmkrptn.modernchat.design.motion.Curve;
import dev.rtmkrptn.modernchat.design.motion.MessagePose;
import dev.rtmkrptn.modernchat.design.motion.MotionNow;
import dev.rtmkrptn.modernchat.design.motion.MotionTokens;
import dev.rtmkrptn.modernchat.design.motion.Movement;
import dev.rtmkrptn.modernchat.design.theme.Theme;
import dev.rtmkrptn.modernchat.design.theme.ThemeTokens;
import dev.rtmkrptn.modernchat.design.theme.Themes;
import dev.rtmkrptn.modernchat.design.token.Token;
import dev.rtmkrptn.modernchat.design.token.TokenTable;
import dev.rtmkrptn.modernchat.design.token.Values;
import dev.rtmkrptn.modernchat.element.ActionButton;
import dev.rtmkrptn.modernchat.element.LineBox;
import dev.rtmkrptn.modernchat.element.Media;
import dev.rtmkrptn.modernchat.element.Message;
import dev.rtmkrptn.modernchat.element.Picture;
import dev.rtmkrptn.modernchat.element.SenderPlacement;
import dev.rtmkrptn.modernchat.element.SurfaceBox;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.util.ARGB;

import static dev.rtmkrptn.modernchat.design.token.DesignTokens.*;

/**
 * The master class of a chat design system: it turns elements into pixels. Modules (the feed,
 * popups, the input bar) hand it elements that say what something is ({@link Message}: who it
 * is from, its run, its time); the system decides how it looks and moves. It never reads a
 * module's own state, and nothing outside it checks which style is on.
 *
 * <ul>
 *   <li><b>Tokens</b>: every size, colour and timing is a named token with a meaning, valued in
 *       the system's {@link TokenTable} and overridable by its theme ({@link #value}).</li>
 *   <li><b>Layout</b>: where a message's text starts, how much narrower it wraps, the gaps
 *       between messages and the padding at the chat's top and bottom.</li>
 *   <li><b>Surfaces</b>: what is drawn behind a message (a strip, a card, a bubble) and on it
 *       (head, time).</li>
 *   <li><b>Motion</b>: its animation elements ({@link Animations}) and motion tokens.</li>
 * </ul>
 * Positions are chat-local GUI pixels; a line's x=0 is its text start once it is in place.
 */
public abstract class DesignSystem {
    private final Look look;
    private final TokenTable tokens;
    private final Animations animations;
    private final Values values = new Values() {
        @Override
        public <T> T get(Token<T> token) {
            return value(token);
        }
    };

    protected DesignSystem(Look look, TokenTable tokens, Animations animations) {
        this.look = look;
        this.tokens = tokens;
        this.animations = animations;
    }

    public final Look look() {
        return look;
    }

    /** The values as designed, before the theme. */
    public final TokenTable tokens() {
        return tokens;
    }

    /** Token values as they are now: the theme's where it sets one, else the table's. */
    public final Values values() {
        return values;
    }

    public final <T> T value(Token<T> token) {
        T themed = ThemeTokens.read(theme(), token);
        return themed != null ? themed : tokens.resolve(token, values);
    }

    protected final int px(Token<Integer> token) {
        return value(token);
    }

    protected final float number(Token<Float> token) {
        return value(token);
    }

    /** This system's theme: the values the player changed. */
    protected final Theme theme() {
        return Themes.of(look);
    }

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
    public int wrapInset(Message message) {
        return 0;
    }

    /** Where the sender's name goes in a message's text. */
    public SenderPlacement senderPlacement(Message message) {
        return SenderPlacement.INLINE;
    }

    /** Where a message's text starts, chat-local. */
    public int textX(Message message) {
        return 0;
    }

    /** Space between two messages' line boxes: of one run ({@code sameRun}), or separate. */
    public final int gap(boolean sameRun) {
        return restyles() ? messageGap(sameRun) : 0;
    }

    protected int messageGap(boolean sameRun) {
        return 0;
    }

    /** Space between separate messages, also kept between the closed chat and a widget under it. */
    public final int separateGap() {
        return gap(false);
    }

    /**
     * Where something kept under the closed chat lines up, chat-local: the left edge of messages
     * from other players.
     */
    public int pinnedX() {
        return 0;
    }

    /** Width of the time shown inside a message's surface, or 0. */
    public int timeWidth(Message message) {
        return 0;
    }

    /** Gap between the end of a message's last line and its time. */
    public int timeGap() {
        return 0;
    }

    /** The inside width a message's surface needs: its widest line, and room for its time. */
    public int contentWidth(Message message, int widest, int lastWidth, boolean lastIsPicture, boolean timeRow) {
        return widest;
    }

    // ---- motion -----------------------------------------------------------------------------

    /** This system's animation elements. */
    public final Animations animations() {
        return animations;
    }

    /** The motion as it plays now: the motion tokens, at the theme's speed and bounce. */
    public final MotionNow motion() {
        float speed = value(SPEED);
        Curve enter = value(ENTER);
        if (Theme.has(look, Theme.Part.BOUNCE) && enter instanceof Curve.Spring s) {
            enter = Curve.spring(s.frequency(), MotionTokens.dampingFor(value(BOUNCE)));
        }
        return new MotionNow(faster(value(PLACE), speed), faster(value(FADE), speed), faster(enter, speed),
                faster(value(EXIT), speed), faster(value(OPEN), speed), value(OPEN_SLIDE),
                faster(value(SCROLL), speed).easeSpeed(), value(GROW_IN));
    }

    private static Curve faster(Curve curve, float speed) {
        return switch (curve) {
            case Curve.Ease e -> Curve.ease(e.speed() * speed);
            case Curve.Spring s -> Curve.spring(s.frequency() * speed, s.damping());
        };
    }

    /**
     * How a message is posed on its way in or out. {@code enter} goes from 0 (just arrived) to 1
     * along the arrival curve (a spring may pass 1 a little); {@code leave} from 0 to 1 as it
     * times out of the closed chat. At enter 1, leave 0 it is {@link MessagePose#REST}.
     */
    public final MessagePose pose(Message message, float enter, float leave) {
        if (enter == 1 && leave == 0) return MessagePose.REST;
        Movement.Subject subject = subject(message);
        return animations.enter().of(message.role()).pose(enter, subject, values)
                .with(animations.exit().of(message.role()).pose(leave, subject, values));
    }

    /** Where a message is, for its movements: its side, and the middle of its surface. */
    protected Movement.Subject subject(Message message) {
        return Movement.Subject.of(message.own(), 0);
    }

    // ---- surfaces ---------------------------------------------------------------------------

    /** Draws what goes behind a message, or some of its lines. Bare media has nothing behind it. */
    public final void drawSurface(ChatComponent.ChatGraphicsAccess access, Message message, SurfaceBox box) {
        if (restyles() && !hasSurface(message)) return;
        surface(access, message, box);
    }

    /** Whether a message has a surface behind it. Bare media (a round video) never has. */
    protected boolean hasSurface(Message message) {
        return !message.bare();
    }

    protected abstract void surface(ChatComponent.ChatGraphicsAccess access, Message message, SurfaceBox box);

    /** Draws what goes on a line of a message (head, time). */
    public final void drawDecorations(GuiGraphicsExtractor g, Message message, LineBox line) {
        if (line.alpha() <= ALPHA_CUTOFF || !restyles()) return;
        decorations(g, message, line);
    }

    protected void decorations(GuiGraphicsExtractor g, Message message, LineBox line) {
    }

    /** Below this opacity a line's decorations are not drawn at all. */
    private static final float ALPHA_CUTOFF = 0.01f;

    // ---- media ------------------------------------------------------------------------------

    /**
     * Draws what is shown over media (progress, badges), over its pixels at ({@code x}, {@code y}),
     * {@code w} by {@code h} in the current pose's units: in chat, and in the dock under the closed chat.
     */
    public void drawMediaOverlays(GuiGraphicsExtractor g, Media media, float x, float y, int w, int h, float alpha) {
        if (alpha <= ALPHA_CUTOFF) return;
        for (Media.Overlay overlay : media.overlays()) {
            switch (overlay) {
                case Media.Progress p -> progress(g, media, x, y, w, h, p.share(), alpha);
                case Media.Badge b -> badge(g, media, x, y, w, h, b.kind(), alpha);
                case Media.Animated a -> label(g, x, y, dev.rtmkrptn.modernchat.Lang.t("media.gif"), alpha);
            }
        }
    }

    /**
     * Media's pixels, {@code w} by {@code h} at ({@code x}, {@code y}): a picture with its corners
     * rounded off as the style's are. A round video's own pixels are round already.
     */
    public void drawMediaPicture(GuiGraphicsExtractor g, Media media, Picture picture, int x, int y, int w, int h,
                                 float alpha) {
        if (alpha <= ALPHA_CUTOFF) return;
        int[] corner = media.shape() == Media.Shape.CIRCLE ? Corners.of(0) : Corners.of(px(MEDIA_ROUNDNESS));
        Rounded.picture(g, picture, x, y, w, h, corner, ARGB.white(alpha));
    }

    /** What media is, on a small dark label in its top left corner. */
    protected void label(GuiGraphicsExtractor g, float x, float y, String text, float alpha) {
        Font font = Minecraft.getInstance().font;
        int padX = px(MEDIA_LABEL_PAD_X), padY = px(MEDIA_LABEL_PAD_Y), inset = px(MEDIA_LABEL_INSET);
        int w = font.width(text) + 2 * padX, h = font.lineHeight - 1 + 2 * padY;
        Rounded.fill(g, x + inset, y + inset, w, h, Corners.of(px(MEDIA_ROUNDNESS)),
                ARGB.color(Opacity.toByte(alpha * number(MEDIA_BADGE_BACKDROP_OPACITY)), px(MEDIA_BADGE_BACKDROP)));
        g.pose().pushMatrix();
        g.pose().translate(x + inset + padX, y + inset + padY);
        g.text(font, text, 0, 0, ARGB.color(Opacity.toByte(alpha), px(MEDIA_BADGE_ICON)), false);
        g.pose().popMatrix();
    }

    /**
     * The place media holds while it loads: its own shape (a disc for a round video) at the size
     * it will have, so nothing changes shape or moves when it arrives. {@code y} is the media's
     * top; the caller may clip to the part it draws.
     */
    public void drawMediaLoading(GuiGraphicsExtractor g, Media media, int x, int y, int w, int h, float alpha) {
        if (alpha <= ALPHA_CUTOFF) return;
        int color = ARGB.color(Opacity.toByte(alpha * number(MEDIA_LOADING_OPACITY)), px(MEDIA_LOADING));
        if (media.shape() == Media.Shape.CIRCLE) {
            int size = Math.min(w, h);
            Ring.disc(g, x + (w - size) / 2f, y + (h - size) / 2f, size, color);
            return;
        }
        Rounded.fill(g, x, y, w, h, Corners.of(px(MEDIA_ROUNDNESS)), color);
    }

    /** How far media has played: a ring round a circle, a bar along a rectangle's bottom. */
    protected void progress(GuiGraphicsExtractor g, Media media, float x, float y, int w, int h, float share, float alpha) {
        int done = ARGB.color(Opacity.toByte(alpha * number(MEDIA_RING_OPACITY)), px(MEDIA_RING));
        int rest = ARGB.color(Opacity.toByte(alpha * number(MEDIA_RING_TRACK_OPACITY)), px(MEDIA_RING));
        int inset = px(MEDIA_RING_INSET), width = px(MEDIA_RING_WIDTH);
        if (media.shape() == Media.Shape.CIRCLE) {
            Ring.draw(g, x, y, Math.min(w, h), inset, width, share, done, rest);
            return;
        }
        // On the fine grid: from inset to inset along the bottom, the played part solid.
        int left = inset, right = w * Ring.FINE - inset, bottom = h * Ring.FINE - inset;
        int split = left + Math.round((right - left) * Math.clamp(share, 0, 1));
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(1f / Ring.FINE, 1f / Ring.FINE);
        g.fill(left, bottom - width, split, bottom, done);
        g.fill(split, bottom - width, right, bottom, rest);
        g.pose().popMatrix();
    }

    /** A round badge with a speaker: at the bottom middle of a circle, the bottom left of a rectangle. */
    protected void badge(GuiGraphicsExtractor g, Media media, float x, float y, int w, int h, Media.Badge.Kind kind,
                         float alpha) {
        int size = px(MEDIA_BADGE), inset = px(MEDIA_BADGE_INSET);
        float left = media.shape() == Media.Shape.CIRCLE ? x + (w - size) / 2f : x + inset;
        float top = y + h - inset - size;
        Ring.disc(g, left, top, size,
                ARGB.color(Opacity.toByte(alpha * number(MEDIA_BADGE_BACKDROP_OPACITY)), px(MEDIA_BADGE_BACKDROP)));
        ChatIcons.Icon icon = kind == Media.Badge.Kind.SOUND_ON ? ChatIcons.Icon.SOUND_ON : ChatIcons.Icon.SOUND_OFF;
        int pad = (size - ChatIcons.SIZE) / 2;
        g.pose().pushMatrix();
        g.pose().translate(left + pad, top + pad);
        ChatIcons.draw(g, icon, 0, 0, ARGB.color(Opacity.toByte(alpha), px(MEDIA_BADGE_ICON)));
        g.pose().popMatrix();
    }

    /** Colours of a link preview card. */
    public abstract LinkPalette linkPalette(boolean own);

    /** Draws the hover popup's panel behind a picture; returns the colour of the site name under it. */
    public abstract int drawPreviewPanel(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1);

    // ---- the input bar's buttons and the shade ------------------------------------------------

    /** {@code rgb} at {@code opacity}, as a colour to draw with. */
    protected final int color(Token<Integer> rgb, float opacity) {
        return ARGB.color(Opacity.toByte(opacity), value(rgb));
    }

    /** A rectangle with its corner pixels left out: the chrome's soft corner. */
    protected static void softRect(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int color) {
        g.fill(x0 + 1, y0, x1 - 1, y1, color);
        g.fill(x0, y0 + 1, x0 + 1, y1 - 1, color);
        g.fill(x1 - 1, y0 + 1, x1, y1 - 1, color);
    }

    /** The colour of a button's icon for its state. */
    protected int iconColor(ActionButton button) {
        return switch (button.state()) {
            case UNAVAILABLE -> color(CHROME_ICON_OFF, 1);
            case ACTIVE -> color(CHROME_ICON_ACTIVE, 1);
            case READY -> color(button.hovered() ? CHROME_ICON_HOVER : CHROME_ICON, 1);
        };
    }

    /** A button in the input bar, in the box (x, y, w, h). */
    public void drawBarButton(GuiGraphicsExtractor g, ActionButton button, int x, int y, int w, int h) {
        if (button.edit() == ActionButton.Edit.LIFTED) {
            softRect(g, x, y, x + w, y + h, color(CHROME_ICON_HOVER, value(CHROME_HOVER_WASH) / 2));
            return;
        }
        if (button.hovered() && button.state() != dev.rtmkrptn.modernchat.api.ChatActions.State.UNAVAILABLE) {
            softRect(g, x, y, x + w, y + h, color(CHROME_ICON_HOVER, value(CHROME_HOVER_WASH)));
        }
        ChatIcons.draw(g, button.icon(), x, y, w, h, iconColor(button));
        drawEditBadge(g, button.edit(), x + w, y);
    }

    /** The + or − in a small badge whose top right corner is at (right, top), while arranging. */
    public void drawEditBadge(GuiGraphicsExtractor g, ActionButton.Edit edit, int right, int top) {
        if (edit != ActionButton.Edit.REMOVABLE && edit != ActionButton.Edit.ADDABLE) return;
        int size = px(EDIT_BADGE);
        int x0 = right - size + px(SPACE_XS), y0 = top - px(SPACE_XS);
        boolean remove = edit == ActionButton.Edit.REMOVABLE;
        softRect(g, x0, y0, x0 + size, y0 + size, color(remove ? CHROME_REMOVE : CHROME_ADD, 1));
        int mark = color(CHROME_BADGE_MARK, 1);
        int mid = y0 + size / 2;
        g.fill(x0 + px(SPACE_S), mid, x0 + size - px(SPACE_S), mid + 1, mark);
        if (!remove) g.fill(x0 + size / 2, y0 + px(SPACE_S), x0 + size / 2 + 1, y0 + size - px(SPACE_S), mark);
    }

    /** The shade behind "more": its panel. */
    public void drawShade(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1) {
        float opacity = number(CHROME_PANEL_OPACITY);
        softRect(g, x0, y0, x1, y1, color(CHROME_EDGE, 1));
        softRect(g, x0 + 1, y0 + 1, x1 - 1, y1 - 1, color(CHROME_PANEL, opacity));
    }

    /**
     * The shade's title row: the title at the left, cut to leave room for the toggle ("Arrange" or
     * "Done") at the right. {@code toggleX} is where the toggle starts.
     */
    public void drawShadeHeader(GuiGraphicsExtractor g, net.minecraft.client.gui.Font font, String title, String toggle,
                                boolean toggleLit, int x0, int toggleX, int y0, int y1) {
        int y = y0 + (y1 - y0 - font.lineHeight) / 2 + 1;
        g.text(font, fit(font, title, toggleX - px(SPACE_M) - x0), x0, y, color(CHROME_TEXT, 1), false);
        g.text(font, toggle, toggleX, y, color(toggleLit ? CHROME_ADD : CHROME_MUTED, 1), false);
    }

    /** Widest a button's name may be, in pixels: what its tile in the shade shows whole. */
    public int buttonNameWidth() {
        return px(SHADE_TILE_WIDTH) - 2 * px(SPACE_S);
    }

    /** A button in the shade: its icon over its label, its shortcut in small under that. */
    public void drawShadeTile(GuiGraphicsExtractor g, net.minecraft.client.gui.Font font, ActionButton button,
                              int x, int y, int w, int h) {
        boolean lifted = button.edit() == ActionButton.Edit.LIFTED;
        softRect(g, x, y, x + w, y + h, color(button.hovered() && !lifted ? CHROME_TILE_HOVER : CHROME_TILE, lifted ? 0.5f : 1));
        if (lifted) return;
        int iconTop = y + px(SPACE_M);
        ChatIcons.draw(g, button.icon(), x, iconTop, w, ChatIcons.SIZE, iconColor(button));
        int labelY = iconTop + ChatIcons.SIZE + px(SPACE_M);
        String label = fit(font, button.label(), buttonNameWidth());
        int labelColor = color(button.state() == dev.rtmkrptn.modernchat.api.ChatActions.State.UNAVAILABLE ? CHROME_MUTED : CHROME_TEXT, 1);
        g.text(font, label, x + (w - font.width(label)) / 2, labelY, labelColor, false);
        drawEditBadge(g, button.edit(), x + w, y);
    }

    /** Where a dragged button will land in the bar: a line at x. */
    public void drawDropMark(GuiGraphicsExtractor g, int x, int y0, int y1) {
        g.fill(x, y0, x + 1, y1, color(CHROME_ADD, 1));
    }

    /** {@code text} cut with "…" to {@code width}. */
    protected static String fit(net.minecraft.client.gui.Font font, String text, int width) {
        if (font.width(text) <= width) return text;
        return font.plainSubstrByWidth(text, width - font.width("…")) + "…";
    }

    /** Behind a link card shown in the hover popup (the card has its own background). */
    public void drawCardPreviewBackdrop(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1) {
    }
}
