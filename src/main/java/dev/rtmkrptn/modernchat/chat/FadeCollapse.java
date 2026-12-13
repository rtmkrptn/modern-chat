package dev.rtmkrptn.modernchat.chat;

import dev.rtmkrptn.modernchat.design.Design;

import net.minecraft.client.multiplayer.chat.GuiMessage;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Closed chat: a message that has faded out gives up its place smoothly, so the messages above
 * it glide down instead of jumping; when chat opens, the place opens again just as smoothly and
 * the message slides back in from below as it fades in. Each message has a collapse amount, 0
 * (takes its full height) to 1 (takes none), eased toward its target at the speed chat opens.
 *
 * <p>Render thread only.
 */
public final class FadeCollapse {
    /** Vanilla's closed chat: a line is gone {@value} ticks after it was added (AlphaCalculator.timeBased). */
    public static final int GONE_AFTER = 200;

    private static Map<GuiMessage, Float> amount = new IdentityHashMap<>();
    private static long lastNanos;
    /** Per line of the pass: the collapsed height of the messages below (newer than) its message. */
    private static float[] below = new float[0];
    /** Per line: its own message's collapsed height. */
    private static float[] own = new float[0];
    /** Per line: index of its message's top line, and the gap above that line. */
    private static int[] topOf = new int[0];
    private static int[] gapAbove = new int[0];
    /** How shown each line is when it does or does not fit the closed chat's smaller area: 0 to 1. */
    private static Map<GuiMessage.Line, Float> fitShown = new IdentityHashMap<>();
    /** Per line of the pass: whether it fits the closed chat. */
    private static boolean[] fitsClosed = new boolean[0];
    /** Lines the closed chat must visit: up to the highest one still fading out. */
    private static int visitLines;

    /** Messages whose place is opening (target 0): they fade in as it opens. */
    private static java.util.Set<GuiMessage> opening = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
    private static List<GuiMessage.Line> passLines = List.of();
    private static boolean focused;
    /** Messages that were on screen in open chat and are gone in closed chat: they fade out as their place closes. */
    private static java.util.Set<GuiMessage> closing = java.util.Collections.newSetFromMap(new IdentityHashMap<>());


    private FadeCollapse() {
    }

    /** Seconds since {@code last} (at most one), or the test's fixed step. */
    public static float frameTime(long last, long now) {
        if (dev.rtmkrptn.modernchat.design.motion.Motion.fixedStep > 0) return dev.rtmkrptn.modernchat.design.motion.Motion.fixedStep;
        return last == 0 ? 1 : Math.min(1, (now - last) / 1e9f);
    }

    /**
     * Eases every message toward its target and returns the lines this pass lays out: all but
     * those of messages fully collapsed. Works out how far each of those lines moves down.
     */
    public static List<GuiMessage.Line> prepare(List<GuiMessage.Line> all, int ticks, boolean chatOpen, int lineHeight,
                                                int closedLines) {
        long now = System.nanoTime();
        float dt = frameTime(lastNanos, now);
        lastNanos = now;
        float k = dev.rtmkrptn.modernchat.design.motion.Motion.ease(dt, Design.current().motion().place().easeSpeed());
        boolean wasOpen = focused;
        focused = chatOpen;
        if (chatOpen) closing.clear();

        Map<GuiMessage, Float> next = new IdentityHashMap<>();
        List<GuiMessage.Line> out = new ArrayList<>(all.size());
        for (GuiMessage.Line line : all) {
            GuiMessage parent = line.parent();
            Float c = next.get(parent);
            if (c == null) {
                float target = !chatOpen && ticks - line.addedTime() >= GONE_AFTER ? 1 : 0;
                Float was = amount.get(parent);
                if (was == null) {
                    // A message that just arrived opens its place too, so the older ones glide up;
                    // anything else (first frame, restyled messages) starts where it should be.
                    // Not while scrolled up: there the view holds still and the new message is out of sight below.
                    boolean scrolled = SmoothScroll.current() > 0 || ChatLayoutState.passScroll() > 0;
                    was = target == 0 && !scrolled && !amount.isEmpty() && ticks - parent.addedTime() <= 2 ? 1f : target;
                }
                c = was + (target - was) * k;
                if (Math.abs(target - c) < 0.01f) c = target;
                next.put(parent, c);
            }
            if (c < 1) {
                out.add(line);
                if (c > 0 && (chatOpen || ticks - line.addedTime() < GONE_AFTER)) opening.add(parent);
                if (wasOpen && !chatOpen && ticks - line.addedTime() >= GONE_AFTER) closing.add(parent);
            }
        }
        amount = next;
        opening.clear();
        closing.removeIf(m -> {
            Float c = next.get(m);
            return c == null || c >= 1;
        });

        // A message keeps its own place and moves as one piece: every line of it drops by the
        // collapsed height of the messages below it. Its own collapse is shown by cutting it off
        // at the top as the messages above slide down over its place (see clipTop).
        int n = out.size();
        below = new float[n];
        own = new float[n];
        topOf = new int[n];
        gapAbove = new int[n];
        float acc = 0;
        for (int start = 0; start < n; ) {
            GuiMessage parent = out.get(start).parent();
            int end = start;
            float height = 0;
            while (end < n && out.get(end).parent() == parent) {
                height += ChatLayoutState.span(out, end, lineHeight);
                end++;
            }
            float c = next.get(parent);
            // Without this message the line below it meets the next one above that stays, and
            // the gap between those two can differ (a sender's cards sit closer than separate
            // runs): count that, or the messages above would slide too far and then jump back.
            // Done once per run of going messages, on its lowest one.
            if (c > 0 && start > 0 && next.get(out.get(start - 1).parent()) <= 0) {
                int up = end;
                while (up < n && next.get(out.get(up).parent()) > 0) up++;
                int gapNow = dev.rtmkrptn.modernchat.module.feed.Feed.gapBetween(out.get(start - 1), out.get(start));
                int gapAfter = up < n ? dev.rtmkrptn.modernchat.module.feed.Feed.gapBetween(out.get(start - 1), out.get(up)) : 0;
                height += gapNow - gapAfter;
            }
            float o = height * c;
            int gap = ChatLayoutState.span(out, end - 1, lineHeight) - lineHeight;
            for (int i = start; i < end; i++) {
                below[i] = acc;
                own[i] = o;
                topOf[i] = end - 1;
                gapAbove[i] = gap;
            }
            acc += o;
            start = end;
        }
        // Lines that open chat shows but the closed chat's smaller area does not: they fade out
        // as chat closes and back in as it opens, instead of vanishing and popping back.
        int m = out.size();
        fitsClosed = new boolean[m];
        int limit = closedLines * lineHeight;
        float used = Design.current().bottomReserve() + Design.current().topReserve();
        GuiMessage.Line lowerShown = null;
        for (int i = 0; i < m; i++) {
            GuiMessage.Line line = out.get(i);
            if (ticks - line.addedTime() >= GONE_AFTER) {
                fitsClosed[i] = true; // gone from the closed chat anyway; its place collapses
                continue;
            }
            used += lineHeight + (lowerShown != null ? dev.rtmkrptn.modernchat.module.feed.Feed.gapBetween(lowerShown, line) : 0);
            lowerShown = line;
            fitsClosed[i] = used <= limit;
        }
        // A message fits only whole: a picture is never shown cut, and it fades out in one piece.
        for (int start = 0; start < m; ) {
            int end = start;
            boolean whole = true;
            while (end < m && out.get(end).parent() == out.get(start).parent()) {
                whole &= fitsClosed[end];
                end++;
            }
            for (int i = start; i < end; i++) fitsClosed[i] = whole;
            start = end;
        }
        Map<GuiMessage.Line, Float> nextShown = new IdentityHashMap<>();
        visitLines = 0;
        for (int i = 0; i < m; i++) {
            GuiMessage.Line line = out.get(i);
            float target = chatOpen || fitsClosed[i] ? 1 : 0;
            Float was = fitShown.get(line);
            float v = was == null ? target : was + (target - was) * k;
            if (Math.abs(target - v) < 0.01f) v = target;
            if (v > 0 || target > 0) nextShown.put(line, v);
            if (!chatOpen && v > 0) visitLines = i + 1;
        }
        fitShown = nextShown;
        // Closed chat: also visit the lines that fit once moved down by the places closing below
        // them; vanilla's page counts those places at full height, so it would leave them out
        // until the collapse ends and then show them at once.
        if (!chatOpen) {
            float cum = Design.current().bottomReserve() + Design.current().topReserve();
            for (int i = 0; i < m; i++) {
                cum += lineHeight + (i > 0 ? dev.rtmkrptn.modernchat.module.feed.Feed.gapBetween(out.get(i - 1), out.get(i)) : 0);
                if (cum - below[i] <= limit + 0.5f) visitLines = Math.max(visitLines, i + 1);
            }
        }
        passLines = out;
        return out;
    }

    /** How far line {@code scroll + k} of this pass moves down: the collapsed height below its message. */
    public static float drop(int scroll, int k) {
        int i = scroll + k;
        if (i < 0 || i >= below.length) return 0;
        float drop = below[i] - (scroll > 0 && scroll < below.length ? below[scroll] : 0);
        // Whole screen pixels only, as the smooth scroll does: pixel text at a fractional
        // position flickers between rows while it moves, which looks like ghosting.
        float f = pixelsPerUnit();
        return f > 0 ? Math.round(drop * f) / f : drop;
    }

    private static float pixelsPerUnit() {
        var mc = net.minecraft.client.Minecraft.getInstance();
        return (float) (Math.max(1, mc.getWindow().getGuiScale()) * dev.rtmkrptn.modernchat.design.theme.Themes.chatScale());
    }

    /**
     * Chat-local y above which line {@code scroll + k} is cut off while its message's place is
     * part collapsed: the bottom of the messages above, sliding over it. NaN when it is whole.
     */
    public static float clipTop(int scroll, int k, int chatBottom, int lineHeight) {
        int i = scroll + k;
        if (i < 0 || i >= own.length || own[i] <= 0) return Float.NaN;
        int kTop = topOf[i] - scroll;
        float layout = Design.current().restyles() ? ChatLayoutState.offset(kTop) : 0;
        float boxTop = chatBottom - kTop * lineHeight - layout - lineHeight;
        float top = boxTop - gapAbove[i] / 2f + drop(scroll, k) + own[i];
        float f = pixelsPerUnit();
        return f > 0 ? Math.round(top * f) / f : top;
    }

    /**
     * Cuts what is drawn next for line {@code k} at its clip top, if it has one; returns whether
     * it did (then call {@link #popClip}). Called with the chat's own pose, before the line moves.
     */
    public static boolean pushClip(net.minecraft.client.gui.@org.jspecify.annotations.Nullable GuiGraphicsExtractor g, int k) {
        if (g == null) return false;
        float top = clipTop(ChatLayoutState.passScroll(), k, ChatLayoutState.chatBottom(),
                dev.rtmkrptn.modernchat.ModernChatClient.chatEntryHeight(net.minecraft.client.Minecraft.getInstance()));
        if (Float.isNaN(top)) return false;
        var screen = new net.minecraft.client.gui.navigation.ScreenRectangle(0, 0, g.guiWidth(), g.guiHeight());
        // A local rectangle from the clip top down past the screen, in screen coordinates.
        float sy = g.pose().m11() * top + g.pose().m21();
        int y0 = (int) Math.ceil(sy);
        var rect = new net.minecraft.client.gui.navigation.ScreenRectangle(0, y0, g.guiWidth(), Math.max(0, g.guiHeight() - y0))
                .intersection(screen);
        if (rect == null) rect = new net.minecraft.client.gui.navigation.ScreenRectangle(0, 0, 0, 0);
        g.pose().pushMatrix();
        g.pose().identity();
        g.enableScissor(rect.left(), rect.top(), rect.right(), rect.bottom());
        g.pose().popMatrix();
        ChatLayoutState.setLineClip(rect);
        return true;
    }

    public static void popClip(net.minecraft.client.gui.@org.jspecify.annotations.Nullable GuiGraphicsExtractor g) {
        if (g != null) g.disableScissor();
        ChatLayoutState.setLineClip(null);
    }

    /** A line coming back (chat opening, or a new message) fades in as its place opens. */
    public static float alpha(GuiMessage.Line line, float alpha) {
        Float v = fitShown.get(line);
        if (v != null && v < 1) alpha *= v;
        if (opening.isEmpty() || !opening.contains(line.parent())) return alpha;
        Float c = amount.get(line.parent());
        return c == null || c <= 0 ? alpha : alpha * (1 - c);
    }

    /** Whether line {@code i} of the pass is past the closed chat's area but still fading out. */
    public static boolean lingering(int i) {
        if (focused || i < 0 || i >= fitsClosed.length || fitsClosed[i]) return false;
        Float v = fitShown.get(passLines.get(i));
        return v != null && v > 0;
    }

    /** How many lines the closed chat visits so those fading out are drawn: at least {@code lines}. */
    public static int visitLines(int lines) {
        return focused ? lines : Math.max(lines, visitLines);
    }

    /**
     * Vanilla's closed-chat fade for a line ({@code AlphaCalculator}); a line that was on screen
     * when chat closed but is past its time fades out as its place closes, instead of vanishing.
     */
    public static float closedAlpha(GuiMessage.Line line, float alpha) {
        if (focused || closing.isEmpty() || !closing.contains(line.parent())) return alpha;
        Float c = amount.get(line.parent());
        return c == null ? alpha : Math.max(alpha, 1 - c);
    }

    /** Whether anything is still moving (tests). */
    public static boolean settled() {
        for (float c : amount.values()) if (c > 0 && c < 1) return false;
        return true;
    }
}
