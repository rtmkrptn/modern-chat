package dev.rtmkrptn.modernchat.chat;

import dev.rtmkrptn.modernchat.design.Design;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;

/**
 * Where each visible chat line goes, for one pass over the chat (drawing, or vanilla's
 * hover/click lookup). Vanilla puts line {@code k} (counted up from the bottom) at
 * {@code k * lineHeight}; the modern look moves it further up by the gaps below it and right to
 * its message's text start. Both are applied by moving the pose around the line, so everything
 * vanilla and Modern Chat draw for the line, and vanilla's mouse lookups, follow.
 *
 * <p>Render thread only.
 */
public final class ChatLayoutState {
    private static ChatComponent.@Nullable ChatGraphicsAccess access;
    private static List<GuiMessage.Line> passLines = List.of();
    private static int passScroll;
    private static int passCount;
    private static int passPage;
    private static int[] offsets = new int[0];
    private static int limit;
    private static int entryHeight = 9;
    /** Pixels every line moves down: the part of a line the smooth scroll is past. */
    private static float residual;
    private static boolean inPass;
    private static int chatBottom;
    private static float contentHeight;
    private static float scrolledPx;
    private static net.minecraft.client.gui.navigation.@Nullable ScreenRectangle clipRect;

    private ChatLayoutState() {
    }

    /** Called before a pass, with the lines vanilla will visit: {@code lines.get(scroll + k)} is line k. */
    public static void begin(ChatComponent.ChatGraphicsAccess passAccess, List<GuiMessage.Line> lines, int scroll,
                             int linesPerPage, int lineHeight, int bottom) {
        access = passAccess;
        GuiGraphicsExtractorHolder.capture();
        entryHeight = lineHeight;
        limit = linesPerPage * lineHeight;
        chatBottom = bottom;
        inPass = true;
        boolean smooth = SmoothScroll.enabled();
        if (!smooth) residual = 0;
        contentHeight = contentHeight(lines, lineHeight);
        float below = 0;
        for (int i = 0; i < Math.min(scroll, lines.size()); i++) below += span(lines, i, lineHeight);
        scrolledPx = smooth ? (float) SmoothScroll.current() : below;
        // Smooth: one more line, for the one sliding in at the top.
        // Closed chat: also the lines it visits above its page while places below close (FadeCollapse).
        int visited = dev.rtmkrptn.modernchat.chat.view.ChatView.active() ? linesPerPage : FadeCollapse.visitLines(linesPerPage);
        int n = Math.max(0, Math.min(lines.size() - scroll, visited + (smooth ? 1 : 0)));
        passLines = lines;
        passScroll = scroll;
        passCount = n;
        passPage = linesPerPage;
        if (!Design.current().restyles() || n == 0) {
            offsets = new int[0];
            return;
        }
        offsets = new int[n];
        offsets[0] = Design.current().bottomReserve();
        for (int k = 1; k < n; k++) {
            offsets[k] = offsets[k - 1] + dev.rtmkrptn.modernchat.module.feed.Feed.gapBetween(lines.get(scroll + k - 1), lines.get(scroll + k));
        }
    }

    /**
     * Whether the line just above {@code line} (older) shows in the closed chat this frame: false
     * when it has faded out or is past the top of the page. Then a card continued from it has no
     * visible top, and {@code line} should draw one. With chat open everything shows (lines past
     * the top are cut by the chat's edge, on purpose), so this is always true there.
     */
    public static boolean shownAbove(GuiMessage.Line line) {
        Minecraft mc = Minecraft.getInstance();
        if (dev.rtmkrptn.modernchat.compat.Mc.chat().isChatFocused()) return true;
        for (int i = passScroll; i < passScroll + passCount && i < passLines.size(); i++) {
            if (passLines.get(i) != line) continue;
            int above = i + 1;
            // Only lines that are drawn count: the closed chat leaves out any that would not fit
            // whole, and its gaps make that fewer than vanilla's page of lines.
            if (above >= passScroll + Math.min(passCount, passPage) || above >= passLines.size()) return false;
            if (!fits(above - passScroll)) return false;
            // Vanilla's fade: full for 9 s, then gone over the 10th.
            int age = dev.rtmkrptn.modernchat.compat.Mc.guiTicks() - passLines.get(above).addedTime();
            double t = Math.clamp((1 - age / 200.0) * 10, 0, 1);
            return t * t > 0.04;
        }
        return true;
    }

    /** The chat's base pose for this pass, before any line is moved: where the screen's right edge is. */
    static final class GuiGraphicsExtractorHolder {
        static float screenRight = Float.NaN;

        static void capture() {
            var g = dev.rtmkrptn.modernchat.render.ChatRenderState.graphics();
            if (g == null || g.pose().m00() <= 0) return;
            screenRight = (g.guiWidth() - g.pose().m20()) / g.pose().m00();
        }
    }

    /** Chat-local x of the screen's right edge, as of the current (or last) chat pass. */
    public static float screenRight() {
        return GuiGraphicsExtractorHolder.screenRight;
    }

    public static void end() {
        access = null;
        inPass = false;
        offsets = new int[0];
    }

    /** Whether line k, moved up, would still start inside the chat area. */
    public static boolean fits(int k) {
        if (FadeCollapse.lingering(passScroll + k)) return true; // fading out above the closed chat
        if (k < 0 || k >= offsets.length) return true;
        // Where the line really is: moved down by the places closing below it (FadeCollapse).
        float drop = FadeCollapse.drop(passScroll, k);
        if (lenient()) {
            // Smooth: draw any line whose card reaches into the area; the clip cuts the overhang.
            float bottom = k * entryHeight + offsets[k] - residual - drop;
            return bottom < limit + Design.current().topReserve() && bottom + entryHeight + Design.current().padY() > 0;
        }
        return (k + 1) * entryHeight + offsets[k] - drop + Design.current().topReserve() <= limit + 0.5f;
    }

    /**
     * Whether line k's text reaches into the area. Text lying wholly outside the clip is drawn
     * unclipped by the game, so it must not be drawn at all.
     */
    public static boolean textFits(int k) {
        if (!fits(k)) return false;
        if (k < 0 || k >= offsets.length || !(lenient())) return true;
        float bottom = k * entryHeight + offsets[k] - residual;
        return bottom + entryHeight > 0 && bottom < limit;
    }

    /** Part-shown lines are drawn (and clipped) while scrolling in open chat; the HUD shows whole lines only. */
    private static boolean lenient() {
        return residual > 0 || SmoothScroll.enabled() && ChatMessages.chatOpen();
    }

    public static float offset(int k) {
        return (k >= 0 && k < offsets.length ? offsets[k] : 0) - residual;
    }

    /** Height a line takes: its box and the gap above it, up to the older line. */
    public static int span(List<GuiMessage.Line> lines, int i, int lineHeight) {
        return lineHeight + (i + 1 < lines.size() ? dev.rtmkrptn.modernchat.module.feed.Feed.gapBetween(lines.get(i), lines.get(i + 1)) : 0);
    }

    public static float contentHeight(List<GuiMessage.Line> lines, int lineHeight) {
        float h = Design.current().topReserve() + Design.current().bottomReserve();
        for (int i = 0; i < lines.size(); i++) h += span(lines, i, lineHeight);
        return h;
    }

    /** Furthest the smooth scroll can go: the oldest line's card just inside the top. */
    public static double maxPx(List<GuiMessage.Line> lines, int linesPerPage, int lineHeight) {
        return Math.max(0, contentHeight(lines, lineHeight) - linesPerPage * lineHeight);
    }

    public static void setResidual(float px) {
        residual = px;
    }

    /** The smooth-scroll clip in screen coordinates while it is on, for chat text. */
    public static net.minecraft.client.gui.navigation.@Nullable ScreenRectangle clipRect() {
        return clipRect;
    }

    /** A cut for the line being drawn (see FadeCollapse.pushClip), in screen coordinates. */
    private static net.minecraft.client.gui.navigation.@Nullable ScreenRectangle lineClip;

    public static void setLineClip(net.minecraft.client.gui.navigation.@Nullable ScreenRectangle rect) {
        lineClip = rect;
    }

    /** The clip for chat text now: the smooth-scroll clip and the line's cut, together. */
    public static net.minecraft.client.gui.navigation.@Nullable ScreenRectangle textClip() {
        if (lineClip == null) return clipRect;
        if (clipRect == null) return lineClip;
        var both = clipRect.intersection(lineClip);
        return both != null ? both : new net.minecraft.client.gui.navigation.ScreenRectangle(0, 0, 0, 0);
    }

    public static void setClipRect(net.minecraft.client.gui.navigation.@Nullable ScreenRectangle rect) {
        clipRect = rect;
    }

    public static boolean inPass() {
        return inPass;
    }

    /** The chat's scale this frame (the chat scale setting). */
    private static float scale = 1f;

    public static void scale(float value) {
        scale = value;
    }

    public static float scale() {
        return scale;
    }

    public static int chatBottom() {
        return chatBottom;
    }

    public static int limit() {
        return limit;
    }

    public static float contentHeight() {
        return contentHeight;
    }

    public static float scrolledPx() {
        return scrolledPx;
    }

    /** Moves the pose so line k is drawn in its place; returns false if nothing was moved. */
    public static boolean push(ChatComponent.ChatGraphicsAccess target, int k, GuiMessage.Line line) {
        if (!Design.current().restyles()) return false;
        int dx = dev.rtmkrptn.modernchat.module.feed.Feed.lineX(line);
        float dy = -offset(k);
        if (dx == 0 && dy == 0) return false;
        target.updatePose(translate(dx, dy));
        return true;
    }

    public static void pop(ChatComponent.ChatGraphicsAccess target, int k, GuiMessage.Line line) {
        int dx = dev.rtmkrptn.modernchat.module.feed.Feed.lineX(line);
        float dy = -offset(k);
        target.updatePose(translate(-dx, -dy));
    }

    /** The scroll position (in lines) of this pass. */
    public static int passScroll() {
        return passScroll;
    }

    public static ChatComponent.@Nullable ChatGraphicsAccess access() {
        return access;
    }

    private static Consumer<org.joml.Matrix3x2f> translate(float x, float y) {
        return m -> m.translate(x, y);
    }

    /**
     * How far up the chat can scroll: far enough that the oldest lines, with their gaps, fill
     * the area from the top.
     */
    public static int maxScroll(List<GuiMessage.Line> lines, int linesPerPage, int lineHeight) {
        if (!Design.current().restyles()) return Math.max(0, lines.size() - linesPerPage);
        int area = linesPerPage * lineHeight - Design.current().topReserve() - Design.current().bottomReserve();
        int used = 0;
        int count = 0;
        for (int i = lines.size() - 1; i >= 0; i--) {
            int h = lineHeight + (count > 0 ? dev.rtmkrptn.modernchat.module.feed.Feed.gapBetween(lines.get(i), lines.get(i + 1)) : 0);
            if (used + h > area) break;
            used += h;
            count++;
        }
        return Math.max(0, lines.size() - Math.max(1, count));
    }
}
