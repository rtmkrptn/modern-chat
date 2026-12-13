package dev.rtmkrptn.modernchat.module.feed;

import dev.rtmkrptn.modernchat.ModernChatClient;
import dev.rtmkrptn.modernchat.chat.ChatLayoutState;
import dev.rtmkrptn.modernchat.chat.ChatMessages;
import dev.rtmkrptn.modernchat.chat.MessageLife;
import dev.rtmkrptn.modernchat.chat.view.ChatView;
import dev.rtmkrptn.modernchat.design.Design;
import dev.rtmkrptn.modernchat.design.DesignSystem;
import dev.rtmkrptn.modernchat.design.motion.MessagePose;
import dev.rtmkrptn.modernchat.element.LineBox;
import dev.rtmkrptn.modernchat.element.Message;
import dev.rtmkrptn.modernchat.element.Role;
import dev.rtmkrptn.modernchat.element.Run;
import dev.rtmkrptn.modernchat.element.Scene;
import dev.rtmkrptn.modernchat.element.Sender;
import dev.rtmkrptn.modernchat.element.SenderPlacement;
import dev.rtmkrptn.modernchat.element.Shape;
import dev.rtmkrptn.modernchat.element.SurfaceBox;
import dev.rtmkrptn.modernchat.element.Timing;
import dev.rtmkrptn.modernchat.render.ChatRenderState;
import dev.rtmkrptn.modernchat.render.MediaSpacer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * The feed module: the chat's list of messages. It knows the game's chat lines and what the mod
 * learned about each message (sender, run, time, layout), and hands the current design system
 * {@link Message} elements; the system decides how they look. Everything that lays out or draws
 * chat lines asks the feed, never the design system with a game line.
 */
public final class Feed {
    /**
     * A player message's text as the game builds it: name, separator, then the message. Fewer
     * parts than this and there is no name to move.
     */
    private static final int NAME = 0, BODY = 2;

    private Feed() {
    }

    private static DesignSystem design() {
        return Design.current();
    }

    // ---- elements ---------------------------------------------------------------------------

    /** {@code message} as an element, with its layout once it has been laid out. */
    public static Message message(GuiMessage message) {
        return message(message.content(), ChatMessages.layout(message));
    }

    /** A message's text as an element, before it has been laid out. */
    public static Message message(Component content) {
        return message(content, null);
    }

    private static Message message(Component content, ChatMessages.@Nullable Layout layout) {
        ChatMessages.Meta meta = ChatMessages.meta(content);
        Role role = switch (ChatMessages.kindOf(meta)) {
            case OWN -> Role.OWN;
            case INCOMING -> Role.OTHER;
            case PLAIN -> Role.SERVER;
            case SERVICE -> Role.SERVICE;
        };
        Sender sender = meta == null || meta.sender() == null ? null : new Sender(meta.sender(), meta.senderName(), meta.accent());
        Run run = null;
        Timing timing = null;
        if (meta != null) {
            run = new Run(meta.stacked(), ChatMessages.joinedBelow(meta), meta.index() == 0,
                    meta.group().firstLineWidth(), meta.group().maxWidth());
            timing = new Timing(meta.receivedMs(), meta.group().startMs() != 0 ? meta.group().startMs() : meta.receivedMs(),
                    meta.sameMinuteAsAbove());
        }
        Shape shape = layout == null ? null : new Shape(layout.firstLineWidth(), layout.maxWidth(), layout.contentWidth());
        boolean alone = meta != null && dev.rtmkrptn.modernchat.media.MediaLinks.alone(content, body(content));
        return new Message(role, sender, run, timing, meta != null && meta.bare(), alone, shape, scene());
    }

    /** What a player wrote: the message without the name in front. */
    private static Component body(Component content) {
        List<Component> parts = content.getSiblings();
        if (parts.size() <= BODY) return content;
        MutableComponent out = Component.empty();
        for (int i = BODY; i < parts.size(); i++) out.append(parts.get(i));
        return out;
    }

    private static Scene scene() {
        float right = ChatLayoutState.screenRight();
        // In the Appearance preview the right of the screen is under the settings: keep to the chat.
        Integer screenRight = Float.isNaN(right) || MessageLife.previewing() ? null : Math.round(right);
        return new Scene(ChatMessages.chatOpen(), ChatMessages.chatWidth(), screenRight);
    }

    // ---- layout -----------------------------------------------------------------------------

    /** The text to lay out for a message: its sender's name where the design system puts it. */
    public static Component forLayout(Component content) {
        ChatMessages.Meta meta = ChatMessages.meta(content);
        List<Component> parts = content.getSiblings();
        if (meta == null || meta.sender() == null || parts.size() <= BODY) return content;
        SenderPlacement placement = design().senderPlacement(message(content));
        if (placement == SenderPlacement.INLINE) return content;
        MutableComponent out = Component.empty().withStyle(content.getStyle());
        if (placement == SenderPlacement.ROW) out.append(parts.get(NAME)).append(Component.literal("\n"));
        for (int i = BODY; i < parts.size(); i++) out.append(parts.get(i));
        return out;
    }

    public static int wrapInset(Component content) {
        return design().wrapInset(message(content));
    }

    public static int timeWidth(Component content) {
        return design().timeWidth(message(content));
    }

    public static int timeGap() {
        return design().timeGap();
    }

    public static int contentWidth(Component content, int widest, int lastWidth, boolean lastIsPicture, boolean timeRow) {
        return design().contentWidth(message(content), widest, lastWidth, lastIsPicture, timeRow);
    }

    /** Where a line's own x=0 goes, chat-local: the text start, less any wrap indent. */
    public static int lineX(GuiMessage.Line line) {
        DesignSystem design = design();
        if (!design.restyles()) return 0;
        int x = design.textX(message(line.parent()));
        ChatMessages.Layout layout = ChatMessages.layout(line.parent());
        if (layout != null && layout.firstLine() != line.content()) x -= ChatMessages.leadingSpace(line.content());
        return x;
    }

    /**
     * Extra pixels between the line {@code upper} and the line {@code lower} just below it: none
     * inside a message; between messages, the design system's gap (of one run, or separate).
     */
    public static int gapBetween(GuiMessage.Line lower, GuiMessage.Line upper) {
        DesignSystem design = design();
        if (!design.restyles() || !upper.endOfEntry() || lower.parent() == upper.parent()) return 0;
        ChatMessages.Meta below = ChatMessages.meta(lower.parent().content());
        ChatMessages.Meta above = ChatMessages.meta(upper.parent().content());
        boolean sameRun = below != null && above != null && below.stacked() && below.group() == above.group();
        return design.gap(sameRun);
    }

    // ---- motion -----------------------------------------------------------------------------

    /** How {@code message} is posed on its way in ({@code enter} to 1) or out ({@code leave} from 0). */
    public static MessagePose pose(DesignSystem design, GuiMessage message, float enter, float leave) {
        if (enter == 1 && leave == 0) return MessagePose.REST;
        return design.pose(message(message), enter, leave);
    }

    // ---- drawing ----------------------------------------------------------------------------

    /**
     * A whole message's surface at once. {@code line} is its bottom line, and the pose is moved
     * for it (x=0 at its text start); {@code top} and {@code bottom} span all its line boxes.
     */
    public static void drawMessage(ChatComponent.ChatGraphicsAccess access, int top, int bottom, int chatWidth,
                                   GuiMessage.Line line, float alpha) {
        ChatMessages.Layout layout = ChatMessages.layout(line.parent());
        int fallback = layout != null ? layout.maxWidth() : Minecraft.getInstance().font.width(line.content());
        drawSurface(access, top, bottom, chatWidth, line, true, true, fallback, alpha);
    }

    /** One line's slice of its message's surface (the line-by-line path); {@code top}/{@code bottom} are its box. */
    public static void drawSlice(ChatComponent.ChatGraphicsAccess access, int top, int bottom, int chatWidth,
                                 GuiMessage.Line line, float alpha) {
        ChatMessages.Layout layout = ChatMessages.layout(line.parent());
        boolean first = layout != null && layout.firstLine() == line.content();
        drawSurface(access, top, bottom, chatWidth, line, first, line.endOfEntry(),
                Minecraft.getInstance().font.width(line.content()), alpha);
    }

    private static void drawSurface(ChatComponent.ChatGraphicsAccess access, int top, int bottom, int chatWidth,
                                    GuiMessage.Line line, boolean first, boolean last, int fallback, float alpha) {
        Message message = message(line.parent());
        // Only a card continued from the message above asks whether that one still shows.
        boolean aboveShown = first && message.joinedAbove() && shownAbove(line);
        design().drawSurface(access, message,
                new SurfaceBox(top, bottom, chatWidth, lineX(line), first, last, fallback, aboveShown, alpha));
    }

    /** Draws what goes on top of a line (head, time); {@code textY} is the y the game drew its text at. */
    public static void drawLineExtras(GuiMessage.Line line, int textY, float alpha) {
        GuiGraphicsExtractor g = ChatRenderState.graphics();
        if (g == null || !design().restyles()) return;
        Minecraft mc = Minecraft.getInstance();
        ChatMessages.Layout layout = ChatMessages.layout(line.parent());
        boolean first = layout != null && layout.firstLine() == line.content();
        LineBox.MediaBox media = line.content() instanceof MediaSpacer spacer && !spacer.card()
                ? new LineBox.MediaBox(spacer.x(), spacer.drawWidth(), spacer.drawHeight(), spacer.band()) : null;
        LineBox box = new LineBox(textY, textY + ModernChatClient.chatEntryBottomToMessageY(mc),
                ModernChatClient.chatEntryHeight(mc), lineX(line), first, line.endOfEntry(), media, alpha);
        design().drawDecorations(g, message(line.parent()), box);
    }

    /**
     * Whether the message above (older than) {@code line}'s still shows: false once it has faded
     * out, so a card continued from it draws its own top.
     */
    private static boolean shownAbove(GuiMessage.Line line) {
        return ChatView.active() ? ChatView.shownAbove(line) : ChatLayoutState.shownAbove(line);
    }
}
