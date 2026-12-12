package dev.rtmkrptn.modernchat.design;

/**
 * One design system's animations.
 *
 * @param place     a message opening or closing its place (arriving, timing out, leaving the closed chat)
 * @param fade      a message fading in or out
 * @param enter     a message's arrival: how it moves into place (see {@link DesignSystem#messagePose})
 * @param exit      a message timing out of the closed chat: how it fades and moves away, before
 *                  its place closes (see {@link dev.rtmkrptn.modernchat.chat.MessageLife})
 * @param open      the chat sliding down to the input bar as it opens, and back
 * @param openShift how far it slides, in GUI pixels; 0 keeps vanilla's place
 * @param scroll    the pixel scroll glide (an {@link Motion#ease} speed)
 * @param growIn    a message that just arrived opens its place from nothing, so the older ones
 *                  glide up; false: it takes its place at once
 */
public record MotionSpec(Curve place, Curve fade, Curve enter, Curve exit, Curve open, float openShift, float scroll,
                         boolean growIn) {
    /**
     * This motion {@code speed} times as fast; with {@code bounce} of 0 to 1 (or -1 to leave it),
     * the arrival spring swings that far past its place (damping 1 - 0.6 * bounce).
     */
    public MotionSpec tuned(float speed, float bounce) {
        Curve in = enter;
        if (bounce >= 0 && in instanceof Curve.Spring s) in = new Curve.Spring(s.frequency(), Math.clamp(1 - 0.6f * bounce, 0.2f, 1f));
        return new MotionSpec(faster(place, speed), faster(fade, speed), faster(in, speed), faster(exit, speed),
                faster(open, speed), openShift, scroll * speed, growIn);
    }

    private static Curve faster(Curve curve, float speed) {
        return switch (curve) {
            case Curve.Ease e -> new Curve.Ease(e.speed() * speed);
            case Curve.Spring s -> new Curve.Spring(s.frequency() * speed, s.damping());
        };
    }
}
