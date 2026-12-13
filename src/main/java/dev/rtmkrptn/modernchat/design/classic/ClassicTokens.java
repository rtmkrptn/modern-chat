package dev.rtmkrptn.modernchat.design.classic;

import dev.rtmkrptn.modernchat.design.component.LinkPalette;
import dev.rtmkrptn.modernchat.design.motion.Animations;
import dev.rtmkrptn.modernchat.design.motion.Curve;
import dev.rtmkrptn.modernchat.design.motion.Movement;
import dev.rtmkrptn.modernchat.design.token.BaseTokens;
import dev.rtmkrptn.modernchat.design.token.Token;
import dev.rtmkrptn.modernchat.design.token.TokenTable;

import static dev.rtmkrptn.modernchat.design.token.DesignTokens.*;

/** Classic's tokens: vanilla's chat, as the game draws it. */
public final class ClassicTokens {
    public static final Token<Integer> STRIP_LEFT = Token.px("classic.stripLeft",
            "Where vanilla's black strip starts, from the text start (it runs a little left of it).");
    public static final Token<Integer> STRIP_PAST_CHAT = Token.px("classic.stripPastChat",
            "How far vanilla's black strip runs past the chat's width.");
    public static final Token<Float> RISE = Token.distance("classic.rise", "How far below its place a new line starts.");

    public static final TokenTable TABLE = TokenTable.builder().from(BaseTokens.TABLE)
            .set(STRIP_LEFT, -4)
            .set(STRIP_PAST_CHAT, 8)
            .set(RISE, 6f)
            .set(SURFACE, 0x000000)
            // The default of vanilla's Text Background Opacity.
            .set(SURFACE_OPACITY, 0.5f)
            // Calm: everything on springs that start and stop gently, without overshoot. No slide when chat opens.
            .set(PLACE, Curve.spring(3.2f, 1f))
            .set(FADE, Curve.spring(3.6f, 1f))
            .set(ENTER, Curve.spring(3f, 1f))
            .set(EXIT, Curve.spring(1f, 1f))
            .set(OPEN, Curve.spring(3.2f, 1f))
            // The game's own input box and buttons: the box 14 high above the screen's bottom,
            // a row of the game's 16 high buttons above it.
            .set(INPUT_BAR_HEIGHT, 14)
            .set(BAR_BUTTON_HEIGHT, 16)
            .build();

    /** A new line rises a few pixels into place as it fades in; a timed-out one fades where it is. */
    public static final Animations ANIMATIONS = new Animations(
            Animations.ByRole.all(new Movement.Rise(RISE)),
            Animations.ByRole.all(new Movement.Still()));

    public static final LinkPalette LINK = new LinkPalette(0x2B2D31, 0x7FA6FF, 0xA0A0A0, 0x7FA6FF, 0xD0D0D0, false, 190, false);
    public static final int PREVIEW_HOST = 0xFFA0A0A0;

    private ClassicTokens() {
    }
}
