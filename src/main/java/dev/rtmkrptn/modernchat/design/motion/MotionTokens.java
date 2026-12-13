package dev.rtmkrptn.modernchat.design.motion;

/** How the theme's bounce setting reshapes a springy arrival. */
public final class MotionTokens {
    /** Damping a full bounce (1) takes off an arrival spring: damping = 1 - this * bounce. */
    public static final float DAMPING_PER_BOUNCE = 0.6f;
    /** The least damping bounce can leave, so a spring always settles. */
    public static final float MIN_DAMPING = 0.2f;
    /** Damping of a spring that settles without passing its target. */
    public static final float CRITICAL_DAMPING = 1f;

    private MotionTokens() {
    }

    /** The bounce setting that gives an arrival spring {@code damping}. */
    public static float bounceFor(float damping) {
        return (CRITICAL_DAMPING - damping) / DAMPING_PER_BOUNCE;
    }

    /** The damping an arrival spring gets for {@code bounce}. */
    public static float dampingFor(float bounce) {
        return Math.clamp(CRITICAL_DAMPING - DAMPING_PER_BOUNCE * bounce, MIN_DAMPING, CRITICAL_DAMPING);
    }
}
