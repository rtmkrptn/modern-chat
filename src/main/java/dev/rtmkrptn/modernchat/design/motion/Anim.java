package dev.rtmkrptn.modernchat.design.motion;

/** One animated number: it moves toward its target along a {@link Curve}. */
public final class Anim {
    /** Longest step a spring is integrated in at once, in seconds, so it stays stable. */
    private static final float SUBSTEP = 1 / 240f;

    private float value;
    private float target;
    private float velocity;

    public Anim(float start) {
        this.value = start;
        this.target = start;
    }

    public void target(float target) {
        this.target = target;
    }

    public float target() {
        return target;
    }

    /** Jumps to {@code v} at rest. */
    public void snap(float v) {
        value = v;
        target = v;
        velocity = 0;
    }

    public void step(float dt, Curve curve) {
        switch (curve) {
            case Curve.Ease e -> {
                value += (target - value) * Motion.ease(dt, e.speed());
                velocity = 0;
                if (Math.abs(target - value) < 0.005f) value = target;
            }
            case Curve.Spring s -> {
                float w = (float) (2 * Math.PI * s.frequency());
                float k = w * w;
                float c = 2 * s.damping() * w;
                float left = Math.min(dt, 0.25f); // a long hitch: settle on, don't fly off
                while (left > 0) {
                    float h = Math.min(SUBSTEP, left);
                    velocity += (k * (target - value) - c * velocity) * h;
                    value += velocity * h;
                    left -= h;
                }
                if (Math.abs(target - value) < 0.002f && Math.abs(velocity) < 0.02f) {
                    value = target;
                    velocity = 0;
                }
            }
        }
    }

    /** {@link #step(float, Curve)} with the snappy curve at {@code speed}. */
    public void step(float dt, float speed) {
        step(dt, Curve.ease(speed));
    }

    public float value() {
        return value;
    }

    public boolean settled() {
        return value == target && velocity == 0;
    }
}
