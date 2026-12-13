package dev.rtmkrptn.modernchat.design.component;

/** Opacity as the game's colours hold it. */
public final class Opacity {
    /** A colour's alpha byte when it is solid. */
    public static final int SOLID = 255;
    /** Below this a surface is not drawn at all (it would round to nothing). */
    public static final float INVISIBLE = 0.003f;

    private Opacity() {
    }

    /** {@code opacity} (0 to 1) as an alpha byte (0 to 255), rounded. */
    public static int toByte(float opacity) {
        return Math.round(opacity * SOLID);
    }
}
