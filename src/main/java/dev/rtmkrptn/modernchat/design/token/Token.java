package dev.rtmkrptn.modernchat.design.token;

import dev.rtmkrptn.modernchat.design.motion.Curve;

/**
 * One named design value: a size, colour, opacity or motion with a meaning of its own. A design
 * system gives each token it uses a value in its {@link TokenTable} (directly, or worked out from
 * other tokens), and a theme may override it. Code reads tokens, never bare numbers.
 *
 * <p>Tokens are compared by identity: each is declared once, as a constant.
 *
 * @param id      a stable dotted name, as saved in theme files
 * @param meaning what the value decides, in one sentence
 */
public record Token<T>(String id, String meaning, Unit unit, Class<T> type) {
    public static Token<Integer> px(String id, String meaning) {
        return new Token<>(id, meaning, Unit.GUI_PX, Integer.class);
    }

    /** A GUI-pixel distance that may be fractional (motion). */
    public static Token<Float> distance(String id, String meaning) {
        return new Token<>(id, meaning, Unit.GUI_PX, Float.class);
    }

    public static Token<Integer> fine(String id, String meaning) {
        return new Token<>(id, meaning, Unit.FINE_PX, Integer.class);
    }

    public static Token<Integer> rgb(String id, String meaning) {
        return new Token<>(id, meaning, Unit.RGB, Integer.class);
    }

    public static Token<Float> opacity(String id, String meaning) {
        return new Token<>(id, meaning, Unit.OPACITY, Float.class);
    }

    public static Token<Integer> opacityByte(String id, String meaning) {
        return new Token<>(id, meaning, Unit.OPACITY_BYTE, Integer.class);
    }

    public static Token<Float> scale(String id, String meaning) {
        return new Token<>(id, meaning, Unit.SCALE, Float.class);
    }

    public static Token<Float> share(String id, String meaning) {
        return new Token<>(id, meaning, Unit.SHARE, Float.class);
    }

    public static Token<Integer> level(String id, String meaning) {
        return new Token<>(id, meaning, Unit.LEVEL, Integer.class);
    }

    public static Token<Curve> curve(String id, String meaning) {
        return new Token<>(id, meaning, Unit.CURVE, Curve.class);
    }

    public static Token<Boolean> flag(String id, String meaning) {
        return new Token<>(id, meaning, Unit.FLAG, Boolean.class);
    }

    @Override
    public boolean equals(Object o) {
        return this == o;
    }

    @Override
    public int hashCode() {
        return System.identityHashCode(this);
    }

    @Override
    public String toString() {
        return id;
    }
}
