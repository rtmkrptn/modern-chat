package dev.rtmkrptn.modernchat.design.motion;

/**
 * How an animated value moves toward its target.
 *
 * <ul>
 *   <li>{@link #ease}: it covers the same share of the way every moment: quick off the mark,
 *       slowing as it arrives. Snappy.</li>
 *   <li>{@link #spring}: a damped spring: it starts gently, speeds up and settles, and keeps its
 *       speed when the target changes on the way, so nothing ever jerks. A damping ratio of 1
 *       settles without passing the target; below 1 it swings a little past and back.</li>
 * </ul>
 */
public sealed interface Curve {
    /** {@code speed}: see {@link Motion#ease}; 30 goes most of the way in a tenth of a second. */
    record Ease(float speed) implements Curve {
    }

    /** {@code frequency} in cycles a second (higher is quicker); {@code damping} ratio, 1 = no overshoot. */
    record Spring(float frequency, float damping) implements Curve {
    }

    static Curve ease(float speed) {
        return new Ease(speed);
    }

    static Curve spring(float frequency, float damping) {
        return new Spring(frequency, damping);
    }

    /** A speed for {@link Motion#ease} that roughly matches this curve, for places that only ease. */
    default float easeSpeed() {
        return switch (this) {
            case Ease e -> e.speed();
            case Spring s -> (float) (2 * Math.PI * s.frequency()) * 0.6f;
        };
    }
}
