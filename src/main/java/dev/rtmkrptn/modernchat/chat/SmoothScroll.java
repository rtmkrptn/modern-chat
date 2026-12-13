package dev.rtmkrptn.modernchat.chat;

import dev.rtmkrptn.modernchat.design.Design;

import dev.rtmkrptn.modernchat.config.ModernChatConfig;

/**
 * Pixel scrolling for the chat, like a messenger: the wheel or trackpad moves a target, and the
 * view glides to it each frame. Vanilla only knows whole lines ({@code chatScrollbarPos}); each
 * frame the pixel position is split into that line index plus a remainder, which moves every
 * line down a few pixels (ChatLayoutState). Render thread only.
 */
public final class SmoothScroll {
    /** Pixels per unit of wheel movement: three lines, like most apps. */
    public static final int LINES_PER_NOTCH = 3;

    private static double target;
    private static double current;
    private static long lastNanos;

    private SmoothScroll() {
    }

    public static boolean enabled() {
        return Design.current().ownChrome() && ModernChatConfig.get().smoothScroll;
    }

    public static void reset() {
        target = 0;
        current = 0;
    }

    /** Glide by {@code px} (positive: towards older messages). */
    public static void scrollBy(double px) {
        target = Math.max(0, target + px);
    }

    /** Move at once, e.g. to keep the view still when a message arrives below it. */
    public static void jumpBy(double px) {
        target = Math.max(0, target + px);
        current = Math.max(0, current + px);
    }

    public static double current() {
        return current;
    }

    /** Advances the glide for this frame and keeps both positions inside {@code [0, max]}. */
    public static void tick(double max) {
        long now = System.nanoTime();
        double dt = lastNanos == 0 ? 0 : Math.min(0.1, (now - lastNanos) / 1e9);
        lastNanos = now;
        target = Math.clamp(target, 0, Math.max(0, max));
        current = Math.clamp(current, 0, Math.max(0, max));
        current += (target - current) * dev.rtmkrptn.modernchat.design.motion.Motion.ease(dt, Design.current().motion().scroll());
        if (Math.abs(target - current) < 0.2) current = target;
    }
}
