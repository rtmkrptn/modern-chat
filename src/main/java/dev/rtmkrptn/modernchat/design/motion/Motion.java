package dev.rtmkrptn.modernchat.design.motion;

/**
 * The clock every animation steps by, so they all move together, and the easing they share.
 * How fast each thing moves is up to the design system (see {@link MotionNow}). Render thread only.
 */
public final class Motion {
    /** Scrolling inside the emoji, GIF and clipboard popups (the same in every system). */
    public static final float POPUP_SCROLL = 18f;

    /** Tests only: a fixed frame time in seconds, so each captured frame shows one step. 0 = real time. */
    public static float fixedStep = 0;

    private Motion() {
    }

    /** Seconds since {@code last} (at most one; one on the first call), or the test's fixed step. */
    public static float since(long last, long now) {
        if (fixedStep > 0) return fixedStep;
        return last == 0 ? 1 : Math.min(1, (now - last) / 1e9f);
    }

    /** How much of the way to its target a value moving at {@code speed} goes in {@code dt} seconds. */
    public static float ease(float dt, float speed) {
        return 1 - (float) Math.exp(-dt * speed);
    }

    /** {@link #ease(float, float)} for a time in double precision. */
    public static double ease(double dt, float speed) {
        return 1 - Math.exp(-dt * speed);
    }
}
