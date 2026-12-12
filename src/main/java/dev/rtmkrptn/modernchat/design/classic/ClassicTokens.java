package dev.rtmkrptn.modernchat.design.classic;

import dev.rtmkrptn.modernchat.design.Curve;
import dev.rtmkrptn.modernchat.design.MotionSpec;
import dev.rtmkrptn.modernchat.design.component.LinkPalette;

/** Classic's tokens: vanilla's chat, as the game draws it. */
public final class ClassicTokens {
    /** Vanilla's black strip runs this far left of the text, and this much past the chat's width. */
    public static final int STRIP_LEFT = -4;
    public static final int STRIP_RIGHT_EXTRA = 8;

    public static final LinkPalette LINK = new LinkPalette(0x2B2D31, 0x7FA6FF, 0xA0A0A0, 0x7FA6FF, 0xD0D0D0, false, 190, false);
    public static final int PREVIEW_HOST = 0xFFA0A0A0;

    /**
     * Classic's motion: calm. Everything moves on springs that start and stop gently, without
     * overshoot; a new line rises a few pixels into place as it fades in. No slide when chat opens.
     */
    public static final MotionSpec MOTION = new MotionSpec(Curve.spring(3.2f, 1f), Curve.spring(3.6f, 1f),
            Curve.spring(3f, 1f), Curve.spring(1f, 1f), Curve.spring(3.2f, 1f), 0f, 16f, true);
    /** How far below its place a new line starts. */
    public static final float RISE = 6f;
    /** Strip opacity: the default of vanilla Text Background Opacity. */
    public static final float OPACITY = 0.5f;

    private ClassicTokens() {
    }
}
