package dev.rtmkrptn.modernchat.chat.view;

import dev.rtmkrptn.modernchat.design.Design;

import dev.rtmkrptn.modernchat.chat.ChatLayoutState;
import dev.rtmkrptn.modernchat.chat.MessageLife;
import dev.rtmkrptn.modernchat.chat.ChatMessages;
import dev.rtmkrptn.modernchat.config.ModernChatConfig;
import dev.rtmkrptn.modernchat.design.motion.Anim;
import dev.rtmkrptn.modernchat.design.DesignSystem;
import dev.rtmkrptn.modernchat.design.motion.MessagePose;
import dev.rtmkrptn.modernchat.design.motion.Motion;
import dev.rtmkrptn.modernchat.render.ChatRenderState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * The chat laid out by message, not by line. Vanilla keeps the messages and splits them into
 * lines; this works out, once per pass, where every message goes and how shown it is, and then
 * drives vanilla's own per-line drawing (backgrounds, text, and the mouse lookup that finds what
 * is under the pointer) from that one layout, so all of them always agree.
 *
 * <p>Each message is a {@link Node} that lives across frames with its own animations: how much
 * of its place it takes ({@code shown}) and how visible it is ({@code alpha}). Things happening
 * (chat opening or closing, a message timing out, a new one arriving, one no longer fitting the
 * closed chat) only change their targets; the animations do the rest, and every message moves to
 * where the others leave room for it.
 *
 * <p>Positions are measured up from the chat's bottom line, in chat-local units. Render thread only.
 */
public final class ChatView {
    /** One message: its lines in this frame, and its animations, which last across frames. */
    public static final class Node {
        Anim shown;
        Anim alpha;
        /** Its arrival, 0 to 1 (a bouncy curve may pass 1): the design system poses it from this. */
        Anim enter;
        /** Its timing out of the closed chat, 0 to 1. */
        Anim leave = new Anim(0);
        // This frame:
        int index;
        int start;
        int end;
        float height;
        float gapAbove;
        float bottom;
        boolean visible;
        /** Was shown in the closed chat last pass. */
        boolean wasInClosed;
        /** Timed out of the closed chat while on screen: on its way out. */
        boolean leaving;

        Node(float start) {
            shown = new Anim(start);
            alpha = new Anim(start);
            enter = new Anim(start == 0 ? 0 : 1);
        }

        /** How much of its place it takes, 0 to 1. */
        public float shown() {
            return Math.clamp(shown.value(), 0, 1);
        }

        /** How many lines this message has. */
        public int lines() {
            return end - start;
        }

        /** How visible it is, 0 to 1. */
        public float alpha() {
            return Math.clamp(alpha.value(), 0, 1);
        }
    }

    private static Map<GuiMessage, Node> nodes = new IdentityHashMap<>();
    private static final List<Node> order = new ArrayList<>();
    private static List<GuiMessage.Line> lines = List.of();
    private static long lastFrame = -1;
    private static long lastNanos;
    private static boolean open;
    private static int lineHeight = 9;
    private static int chatBottom;
    private static boolean driving;
    private static @Nullable Node current;
    /** Screen pixels per chat-local unit, this pass. */
    private static float pixels = 1;
    /** How far past whole GUI pixels the open-chat slide is, this pass (see ChatComponentMixin). */
    private static float openFraction;

    private ChatView() {
    }

    /** The open-chat slide's offset past the whole GUI pixels vanilla's chat was moved by. */
    public static void openFraction(float fraction) {
        openFraction = fraction;
    }

    /** Whether the chat is drawn through this view (the setting), rather than vanilla's line loop. */
    public static boolean active() {
        return ModernChatConfig.get().newRenderer;
    }

    /**
     * Lays the chat out for one pass. {@code all} is vanilla's lines, newest first;
     * {@code closedHeight} is the closed chat's height (vanilla's unfocused setting).
     */
    public static void layout(List<GuiMessage.Line> all, int ticks, boolean chatOpen, int lh, int bottom,
                              int closedHeight, float scrolledPx) {
        lines = all;
        open = chatOpen;
        lineHeight = lh;
        chatBottom = bottom;
        boolean stepNow = ChatRenderState.frame() != lastFrame;
        float dt = 0;
        if (stepNow) {
            long now = System.nanoTime();
            dt = Motion.since(lastNanos, now);
            lastNanos = now;
            lastFrame = ChatRenderState.frame();
        }

        // Messages, newest first, each with its lines [start, end): start is its bottom line.
        Map<GuiMessage, Node> next = new IdentityHashMap<>();
        order.clear();
        boolean known = !nodes.isEmpty();
        for (int i = 0; i < all.size(); ) {
            GuiMessage parent = all.get(i).parent();
            int end = i;
            while (end < all.size() && all.get(end).parent() == parent) end++;
            Node node = nodes.get(parent);
            if (node == null) {
                // A message that just arrived opens its place and fades in, so the older ones glide
                // up; anything else (first frame, a rebuilt list) starts where it should be.
                boolean fresh = known && scrolledPx <= 0 && MessageLife.justArrived(parent)
                        && Design.current().motion().growIn();
                node = new Node(fresh ? 0 : -1);
            }
            node.index = order.size();
            node.start = i;
            node.end = end;
            node.height = (end - i) * (float) lh;
            next.put(parent, node);
            order.add(node);
            i = end;
        }
        nodes = next;

        // What each message should be: in open chat, everything; closed, what is still in the
        // closed chat (MessageLife decides) and fits its height. A message fits if all of it does.
        float used = Design.current().bottomReserve() + Design.current().topReserve();
        Node lowerCandidate = null;
        for (Node node : order) {
            boolean fresh = MessageLife.inClosedChat(all.get(node.start).parent());
            boolean fits = false;
            if (fresh) {
                float gap = lowerCandidate == null ? 0 : gap(lowerCandidate, node);
                fits = used + gap + node.height <= closedHeight + 0.5f;
                used += gap + node.height;
                lowerCandidate = node;
            }
            node.visible = chatOpen || (fresh && fits);
            // Timed out while on screen in the closed chat: its style's exit animation. Hidden
            // any other way (chat closing, pushed past the top) it just fades.
            if (!chatOpen && node.wasInClosed && !fresh) node.leaving = true;
            if (chatOpen || fresh) node.leaving = false;
            node.wasInClosed = !chatOpen && node.visible;
        }

        dev.rtmkrptn.modernchat.design.motion.MotionNow motion = Design.current().motion();
        for (Node node : order) {
            node.enter.target(1);
            if (node.leaving) {
                // On its way out: it fades (and its style may move it) in its place, and the
                // place closes once it has faded.
                node.alpha.target(0);
                node.leave.target(1);
                node.shown.target(node.alpha() > 0.05f ? 1 : 0);
            } else {
                node.shown.target(node.visible ? 1 : 0);
                node.alpha.target(node.visible ? 1 : 0);
                node.leave.target(0);
                if (!node.visible && node.alpha.value() <= 0.003f) node.leave.snap(0);
            }
            if (node.shown.value() < 0) {
                node.shown = settle(node.shown);
                node.alpha = settle(node.alpha);
            }
            if (stepNow) {
                node.shown.step(dt, motion.place());
                node.alpha.step(dt, node.leaving ? motion.exit() : motion.fade());
                node.enter.step(dt, motion.enter());
                node.leave.step(dt, motion.exit());
            }
        }

        // Places: each message sits on what the newer ones below it take, gaps included. The gap
        // above a message is to the next one up, blending toward the one after while that one
        // opens or closes, so nothing jumps when it is done.
        Minecraft mc = Minecraft.getInstance();
        pixels = (float) (Math.max(1, mc.getWindow().getGuiScale()) * dev.rtmkrptn.modernchat.design.theme.Themes.chatScale());
        // Less what the open-chat slide has moved past whole GUI pixels, so it glides smoothly.
        float base = Design.current().bottomReserve() - (chatOpen ? scrolledPx : 0)
                - openFraction / (float) dev.rtmkrptn.modernchat.design.theme.Themes.chatScale();
        for (int n = 0; n < order.size(); n++) {
            Node node = order.get(n);
            node.bottom = snap(base);
            Node above = n + 1 < order.size() ? order.get(n + 1) : null;
            float gap = 0;
            if (above != null) {
                gap = gap(node, above);
                float s = above.shown();
                if (s < 1) {
                    Node after = n + 2 < order.size() ? order.get(n + 2) : null;
                    gap = gap * s + (after != null ? gap(node, after) : 0) * (1 - s);
                }
            }
            node.gapAbove = gap;
            base += (node.height + (above != null ? gap(node, above) : 0)) * node.shown();
        }
    }

    private static Anim settle(Anim a) {
        return new Anim(a.target());
    }

    private static float gap(Node lower, Node upper) {
        return dev.rtmkrptn.modernchat.module.feed.Feed.gapBetween(lines.get(lower.end - 1), lines.get(upper.start));
    }

    /** Whole screen pixels only, so pixel text stays crisp and does not shimmer while it moves. */
    private static float snap(float y) {
        return pixels > 0 ? Math.round(y * pixels) / pixels : y;
    }

    /**
     * One pass: hands every shown line to vanilla's line consumer, moved into its place. Oldest
     * first, as vanilla draws. Returns how many lines it drew.
     *
     * <p>{@code backgrounds}: vanilla's background pass. Each message gets its card drawn once,
     * whole (the consumer is called with its bottom line; see {@link #current()}), instead of a
     * strip per line that would show seams wherever strips overlap while it is see-through.
     * Otherwise the text pass, which is also the mouse lookup: every text line in view; the empty
     * lines that hold a picture are always passed, so the picture is drawn whole from its top.
     */
    public static int forEach(ChatComponent.ChatGraphicsAccess access, ChatComponent.LineConsumer consumer,
                              boolean backgrounds) {
        boolean lenient = open && dev.rtmkrptn.modernchat.chat.SmoothScroll.enabled();
        int limit = ChatLayoutState.limit() + Design.current().topReserve();
        GuiGraphicsExtractor g = ChatRenderState.graphics();
        DesignSystem design = Design.current();
        int drawn = 0;
        driving = true;
        try {
        for (int n = order.size() - 1; n >= 0; n--) {
            Node node = order.get(n);
            GuiMessage message = lines.get(node.start).parent();
            MessagePose pose = dev.rtmkrptn.modernchat.module.feed.Feed.pose(design, message, node.enter.value(), node.leave.value());
            float alpha = node.alpha() * pose.alpha();
            if (alpha <= 0.003f) continue;
            if (open && (node.bottom > limit || node.bottom + node.height < -lineHeight)) continue;
            float s = node.shown();
            // Part collapsed: the messages above slide over it; cut it where they reach, halfway
            // into the gap. The oldest message has nothing above to slide over it, so it is never
            // cut: it fades in or out whole, and its top edge never lags behind the rest.
            boolean oldest = n == order.size() - 1;
            float cut = node.bottom + (node.height + node.gapAbove) * s - node.gapAbove / 2;
            boolean clipped = s < 1 && !oldest && pushClip(g, cut);
            // The pose, around the message's middle (lines are drawn as if they were vanilla's
            // bottom line, then moved up by their place).
            boolean posed = pose.moves();
            float px = pose.pivotX();
            float py = chatBottom - node.bottom - node.height / 2;
            if (posed) {
                access.updatePose(m -> m.translate(pose.dx(), pose.dy()).translate(px, py)
                        .scale(pose.scale(), pose.scale()).translate(-px, -py));
            }
            try {
                if (backgrounds) {
                    GuiMessage.Line line = lines.get(node.start);
                    float dx = Design.current().restyles() ? dev.rtmkrptn.modernchat.module.feed.Feed.lineX(line) : 0;
                    float up = node.bottom;
                    current = node;
                    access.updatePose(m -> m.translate(dx, -up));
                    try {
                        consumer.accept(line, 0, alpha);
                    } finally {
                        access.updatePose(m -> m.translate(-dx, up));
                        current = null;
                    }
                    drawn++;
                    continue;
                }
                // Top line first: a picture is drawn whole from its top line, and what goes over
                // it from lower lines (a bubble's time on its corner) must come after it.
                for (int i = node.end - 1; i >= node.start; i--) {
                    float up = node.bottom + (i - node.start) * lineHeight;
                    GuiMessage.Line line = lines.get(i);
                    boolean picture = line.content() instanceof dev.rtmkrptn.modernchat.render.MediaSpacer;
                    if (open && !picture && !lenient && (up + lineHeight > limit || up < -0.5f)) continue;
                    if (open && !picture && lenient && (up > limit || up + lineHeight + Design.current().padY() < 0)) continue;
                    float dx = Design.current().restyles() ? dev.rtmkrptn.modernchat.module.feed.Feed.lineX(line) : 0;
                    access.updatePose(m -> m.translate(dx, -up));
                    try {
                        consumer.accept(line, 0, alpha);
                    } finally {
                        access.updatePose(m -> m.translate(-dx, up));
                    }
                    drawn++;
                }
            } finally {
                if (posed) {
                    access.updatePose(m -> m.translate(px, py).scale(1 / pose.scale(), 1 / pose.scale())
                            .translate(-px, -py).translate(-pose.dx(), -pose.dy()));
                }
                if (clipped) popClip(g);
            }
        }
        } finally {
            driving = false;
        }
        return drawn;
    }

    /** Cuts what is drawn next above chat-local height {@code up} (measured up from the bottom). */
    private static boolean pushClip(@Nullable GuiGraphicsExtractor g, float up) {
        if (g == null) return false;
        float y = chatBottom - up;
        float sy = g.pose().m11() * y + g.pose().m21();
        int y0 = Math.max(0, (int) Math.ceil(sy));
        ScreenRectangle rect = new ScreenRectangle(0, y0, g.guiWidth(), Math.max(0, g.guiHeight() - y0));
        g.pose().pushMatrix();
        g.pose().identity();
        g.enableScissor(rect.left(), rect.top(), rect.right(), rect.bottom());
        g.pose().popMatrix();
        ChatLayoutState.setLineClip(rect);
        return true;
    }

    private static void popClip(@Nullable GuiGraphicsExtractor g) {
        if (g != null) g.disableScissor();
        ChatLayoutState.setLineClip(null);
    }

    /**
     * Whether the message above (older than) {@code line}'s shows: false once it has faded out,
     * so a card continued from it draws its own top.
     */
    public static boolean shownAbove(GuiMessage.Line line) {
        Node node = nodes.get(line.parent());
        if (node == null) return true;
        int n = node.index + 1;
        return n < order.size() && order.get(n).alpha() > 0.04f;
    }

    /** In the background pass: the message whose card is being drawn. */
    public static @Nullable Node current() {
        return current;
    }

    /** Whether vanilla's line loop is being driven by this view right now. */
    public static boolean driving() {
        return driving;
    }

    /** The node of a message this frame, if laid out (tests). */
    public static @Nullable Node node(GuiMessage message) {
        return nodes.get(message);
    }

    /** Whether every animation has reached its target (tests). */
    public static boolean settled() {
        for (Node node : order) {
            if (!node.shown.settled() || !node.alpha.settled() || !node.enter.settled() || !node.leave.settled()) return false;
        }
        return true;
    }
}
