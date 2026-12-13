package dev.rtmkrptn.modernchat.design.messenger;

import dev.rtmkrptn.modernchat.ModernChatClient;
import dev.rtmkrptn.modernchat.chat.ChatLayoutState;
import dev.rtmkrptn.modernchat.chat.ChatMessages;
import dev.rtmkrptn.modernchat.design.DesignSystem;
import dev.rtmkrptn.modernchat.design.Look;
import dev.rtmkrptn.modernchat.design.MessagePose;
import dev.rtmkrptn.modernchat.design.component.Bubble;
import dev.rtmkrptn.modernchat.design.component.Head;
import dev.rtmkrptn.modernchat.design.component.LinkPalette;
import dev.rtmkrptn.modernchat.design.component.Panel;
import dev.rtmkrptn.modernchat.design.component.TimeLabel;
import dev.rtmkrptn.modernchat.render.MediaSpacer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.ARGB;
import org.jspecify.annotations.Nullable;

import dev.rtmkrptn.modernchat.design.theme.Corners;
import dev.rtmkrptn.modernchat.design.theme.Theme;
import dev.rtmkrptn.modernchat.design.theme.Themes;

import java.util.List;

import static dev.rtmkrptn.modernchat.design.Space.*;
import static dev.rtmkrptn.modernchat.design.messenger.MessengerTokens.*;

/**
 * Messenger: after Telegram. Every message a bubble with its time in the corner; other players
 * on the left with the name on a run's first bubble and their head by its last, which has the
 * tail; your own blue, on the right. Joins, deaths and command replies are centred pills.
 */
public final class MessengerSystem extends DesignSystem {
    public MessengerSystem() {
        super(Look.MESSENGER, MOTION);
    }

    /** This style's theme: the live colours, sizes and spacing. */
    private static Theme t() {
        return Themes.of(Look.MESSENGER);
    }

    @Override
    public boolean restyles() {
        return true;
    }

    // ---- layout -----------------------------------------------------------------------------

    @Override
    public int pinnedX() {
        return INCOMING_LEFT;
    }

    @Override
    public int padY() {
        return t().padY;
    }

    @Override
    public int wrapInset(Component content) {
        return switch (ChatMessages.kindOf(ChatMessages.meta(content))) {
            case OWN -> 2 * t().padX + TAIL + S + OWN_AIR;
            case INCOMING -> (INCOMING_LEFT - EDGE) + 2 * t().padX + INCOMING_AIR;
            case PLAIN -> (PLAIN_LEFT - EDGE) + 2 * t().padX + PLAIN_AIR;
            case SERVICE -> 2 * t().padX + SERVICE_AIR;
        };
    }

    /** The name on its own row on the first bubble of someone else's run; none on your own. */
    @Override
    public Component forLayout(Component content) {
        ChatMessages.Meta meta = ChatMessages.meta(content);
        List<Component> parts = content.getSiblings();
        if (meta == null || meta.sender() == null || parts.size() < 3) return content;
        MutableComponent out = Component.empty().withStyle(content.getStyle());
        if (meta.kind() == ChatMessages.Kind.INCOMING && !meta.stacked()) {
            out.append(parts.get(0)).append(Component.literal("\n"));
        }
        for (int i = 2; i < parts.size(); i++) out.append(parts.get(i));
        return out;
    }

    @Override
    public int textX(GuiMessage message) {
        return bubbleLeft(message) + t().padX;
    }

    @Override
    protected int messageGap(boolean sameRun) {
        return (sameRun ? t().gapJoined : t().gapSeparate) + 2 * t().padY;
    }

    /** Bubbles show their time in the corner (pills don't). */
    private static boolean timed(ChatMessages.@Nullable Meta meta) {
        return meta != null && meta.kind() != ChatMessages.Kind.SERVICE && !meta.sameMinuteAsAbove();
    }

    @Override
    public int timeWidth(Component content) {
        ChatMessages.Meta meta = ChatMessages.meta(content);
        return timed(meta) ? Minecraft.getInstance().font.width(meta.time()) : 0;
    }

    @Override
    public int timeGap() {
        return TIME_GAP;
    }

    @Override
    public int contentWidth(Component content, int maxWidth, int lastWidth, boolean lastIsPicture, boolean timeRow) {
        int t = timeWidth(content);
        if (t <= 0) return maxWidth;
        if (timeRow) return Math.max(maxWidth, t);
        if (lastIsPicture) return Math.max(maxWidth, t + TIME_ON_PICTURE);
        return Math.max(maxWidth, lastWidth + TIME_GAP + t);
    }

    /** Chat-local x of your own bubbles' right edge, tail included: the far right of the screen. */
    private static int ownRight() {
        float right = ChatLayoutState.screenRight();
        // In the Appearance preview the right of the screen is under the settings: keep to the chat.
        if (Float.isNaN(right) || dev.rtmkrptn.modernchat.chat.MessageLife.previewing()) return ChatMessages.chatWidth();
        return Math.round(right) - OWN_RIGHT_INSET;
    }

    private static int bubbleWidth(GuiMessage message) {
        ChatMessages.Layout layout = ChatMessages.layout(message);
        return (layout != null ? layout.contentWidth() : 0) + 2 * t().padX;
    }

    /** Chat-local x of a message's bubble's left edge. */
    private static int bubbleLeft(GuiMessage message) {
        return switch (ChatMessages.kindOf(ChatMessages.meta(message.content()))) {
            case OWN -> ownRight() - TAIL - bubbleWidth(message);
            case INCOMING -> INCOMING_LEFT;
            case PLAIN -> PLAIN_LEFT;
            // Centred across the whole messenger area (own bubbles reach the screen's right edge).
            case SERVICE -> Math.max(EDGE, (EDGE + ownRight() - bubbleWidth(message)) / 2);
        };
    }

    // ---- motion -----------------------------------------------------------------------------

    /**
     * Bubbles fly in from their sender's side and drift back toward it as they time out; pills
     * pop up from a little smaller. {@code enter} may pass 1 a little: the bubble swings past its
     * place and back.
     */
    @Override
    public MessagePose messagePose(GuiMessage message, float enter, float leave) {
        if (enter == 1 && leave == 0) return MessagePose.REST;
        ChatMessages.Kind kind = ChatMessages.kindOf(ChatMessages.meta(message.content()));
        float in = 1 - enter;
        float alpha = Math.clamp(enter / OPAQUE_AT, 0, 1);
        if (kind == ChatMessages.Kind.SERVICE) {
            float scale = 1 - (1 - PILL_FROM) * in;
            return new MessagePose(0, 0, scale, alpha, bubbleLeft(message) + bubbleWidth(message) / 2f);
        }
        float side = kind == ChatMessages.Kind.OWN ? 1 : -1;
        return new MessagePose(side * (in * FLY_IN + leave * DRIFT_OUT), 0, 1, alpha, 0);
    }

    // ---- surfaces ---------------------------------------------------------------------------

    @Override
    protected void drawSurface(ChatComponent.ChatGraphicsAccess access, int top, int bottom, int chatWidth,
                               float backgroundOpacity, GuiMessage.Line line, boolean first, boolean last,
                               int fallbackWidth, float alpha) {
        float a = t().opacity * alpha;
        if (a <= 0.003f) return;
        GuiMessage message = line.parent();
        ChatMessages.Layout layout = ChatMessages.layout(message);
        ChatMessages.Meta meta = ChatMessages.meta(message.content());
        ChatMessages.Kind kind = ChatMessages.kindOf(meta);
        int lineX = lineX(line);

        int left = bubbleLeft(message) - lineX;
        int right = left + (layout != null ? bubbleWidth(message) : fallbackWidth + 2 * t().padX);
        int y0 = first ? top - t().padY : top;
        int y1 = last ? bottom + t().padY : bottom;
        int rgb = t().rgb(switch (kind) {
            case OWN -> Theme.Color.OWN_SURFACE;
            case SERVICE -> Theme.Color.SERVICE;
            default -> Theme.Color.SURFACE;
        });
        int color = ARGB.color(Math.round((kind == ChatMessages.Kind.SERVICE ? SERVICE_OPACITY * a : a) * 255), rgb);
        // The tail goes on the last bubble of a run, on the sender's side.
        boolean tail = last && kind != ChatMessages.Kind.SERVICE && !ChatMessages.joinedBelow(meta);
        Bubble.Tail side = !tail ? Bubble.Tail.NONE : kind == ChatMessages.Kind.OWN ? Bubble.Tail.RIGHT : Bubble.Tail.LEFT;
        Bubble.draw(access, left, y0, right, y1, first, last, Corners.of(t().roundness), side, TAIL, TAIL_H, color);
    }

    /** The head beside a run's last bubble, and the time in each bubble's corner (on a pill over a picture). */
    @Override
    protected void drawExtras(GuiGraphicsExtractor g, GuiMessage.Line line, int messageY, float alpha) {
        if (!line.endOfEntry()) return;
        GuiMessage message = line.parent();
        ChatMessages.Layout layout = ChatMessages.layout(message);
        ChatMessages.Meta meta = ChatMessages.meta(message.content());
        if (layout == null || meta == null) return;
        Minecraft mc = Minecraft.getInstance();
        int lineX = lineX(line);
        int boxBottom = messageY + ModernChatClient.chatEntryBottomToMessageY(mc);

        if (meta.kind() == ChatMessages.Kind.INCOMING && meta.headed() && !ChatMessages.joinedBelow(meta)) {
            Head.draw(g, meta, EDGE - lineX, boxBottom + t().padY - HEAD, HEAD, alpha);
        }
        if (!timed(meta)) return;
        Font font = mc.font;
        String time = meta.time();
        int w = font.width(time);
        if (line.content() instanceof MediaSpacer spacer && !spacer.card()) {
            // Over the picture's bottom-right corner, on a dark pill.
            int bandHeight = ModernChatClient.chatEntryHeight(mc);
            int picBottom = boxBottom - bandHeight + (spacer.drawHeight() - spacer.band() * bandHeight);
            int y = picBottom - 9 - S;
            int x = spacer.x() + spacer.drawWidth() - w - 2 * S;
            TimeLabel.pill(g, font, time, x, y, S, XS, TIME_PILL, TIME_PILL_ALPHA, TIME_ON_PICTURE_TEXT, alpha);
            return;
        }
        int x = textX(message) - lineX + layout.contentWidth() - w;
        TimeLabel.plain(g, font, time, x, messageY, meta.kind() == ChatMessages.Kind.OWN ? t().rgb(Theme.Color.OWN_TIME) : t().rgb(Theme.Color.TIME), alpha);
    }

    @Override
    public LinkPalette linkPalette(boolean own) {
        return own ? OWN_LINK : LINK;
    }

    @Override
    public int drawPreviewPanel(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1) {
        Panel.pixel(g, x0, y0, x1, y1, Corners.of(t().roundness), PREVIEW_FILL, 0);
        return PREVIEW_HOST;
    }
}
