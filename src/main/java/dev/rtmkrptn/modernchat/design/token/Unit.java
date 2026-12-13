package dev.rtmkrptn.modernchat.design.token;

/** What a token's value measures. */
public enum Unit {
    /** GUI pixels: the game's own pixels at its GUI scale. */
    GUI_PX,
    /** Fine pixels: half a GUI pixel, the grid chat surfaces are drawn on (see Fine). */
    FINE_PX,
    /** A colour, 0xRRGGBB. */
    RGB,
    /** Opacity from 0 (clear) to 1 (solid). */
    OPACITY,
    /** Opacity from 0 (clear) to 255 (solid). */
    OPACITY_BYTE,
    /** A size multiplier: 1 is as designed. */
    SCALE,
    /** A share of the way, from 0 to 1. */
    SHARE,
    /** A step on a fixed scale, such as corner roundness. */
    LEVEL,
    /** How a value moves toward its target (see Curve). */
    CURVE,
    /** On or off. */
    FLAG
}
