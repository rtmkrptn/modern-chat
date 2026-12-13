package dev.rtmkrptn.modernchat.design.modern;

import dev.rtmkrptn.modernchat.design.component.LinkPalette;
import dev.rtmkrptn.modernchat.design.motion.Animations;
import dev.rtmkrptn.modernchat.design.motion.Curve;
import dev.rtmkrptn.modernchat.design.token.BaseTokens;
import dev.rtmkrptn.modernchat.design.token.Token;
import dev.rtmkrptn.modernchat.design.token.TokenTable;

import static dev.rtmkrptn.modernchat.design.token.DesignTokens.*;

/** Modern's tokens: every size, colour and speed the Modern look uses. */
public final class ModernTokens {
    public static final Token<Integer> HEAD_TO_TEXT = Token.px("modern.headToText", "Between a card's head and its text.");
    public static final Token<Integer> PAST_CHAT = Token.px("modern.pastChat",
            "How far a card may reach past the chat's right edge.");
    public static final Token<Integer> BAR = Token.fine("modern.bar", "Width of the edge bar in everyone else's colour.");
    public static final Token<Integer> OWN_BAR = Token.fine("modern.ownBar", "Width of the edge bar on your own cards.");
    public static final Token<Integer> BAR_OPACITY = Token.opacityByte("modern.barOpacity",
            "How solid everyone else's edge bars are (yours are solid).");
    public static final Token<Integer> DIVIDER_WIDTH = Token.fine("modern.dividerWidth",
            "Thickness of the divider between messages of one card.");

    public static final TokenTable TABLE = TokenTable.builder().from(BaseTokens.TABLE)
            // Cards start at the chat area's left edge; vanilla text starts S in.
            .derive(EDGE, v -> -v.px(SPACE_S))
            .derive(SURFACE_PAD_X, v -> v.px(SPACE_M))
            // 3px of card around the letters.
            .derive(SURFACE_PAD_Y, v -> v.px(SPACE_S))
            // A 1px divider with S of card on each side.
            .derive(GAP_IN_RUN, v -> v.px(SPACE_S) + v.px(SPACE_XS) + v.px(SPACE_S))
            .derive(GAP_BETWEEN, v -> v.px(SPACE_L))
            .set(ROUNDNESS, 2)
            .derive(HEAD_TO_TEXT, v -> v.px(SPACE_M))
            .derive(PAST_CHAT, v -> v.px(SPACE_M))
            .set(BAR, 1)
            .set(OWN_BAR, 2)
            .set(BAR_OPACITY, 200)
            .set(DIVIDER_WIDTH, 1)
            // Snappy: places and fades most of the way in a tenth of a second; a timed-out card
            // fades where it is, then its place closes.
            .set(PLACE, Curve.ease(30f))
            .set(FADE, Curve.ease(30f))
            .set(ENTER, Curve.ease(30f))
            .set(EXIT, Curve.ease(7f))
            .set(OPEN, Curve.ease(30f))
            // Open chat slides down to just above the input bar, S over the screen's margin.
            .derive(OPEN_SLIDE, v -> (float) (v.px(VANILLA_CHAT_BOTTOM)
                    - (v.px(INPUT_BAR_HEIGHT) + v.px(SPACE_S) + v.px(SCREEN_MARGIN))))
            .build();

    /** A new card opens its place and fades in where it is. */
    public static final Animations ANIMATIONS = Animations.still();

    public static final LinkPalette LINK = new LinkPalette(0x1E232C, 0x5B8CFF, 0x7C8594, 0xFFFFFF, 0xB8C0CC, true, 255, true);
    public static final LinkPalette OWN_LINK = new LinkPalette(0x22385A, 0x8FB3FF, 0x8FB3D9, 0xFFFFFF, 0xC4D4EA, true, 255, true);
    public static final int PREVIEW_BORDER = 0xFF2A303A;
    public static final int PREVIEW_FILL = 0xFF14171D;
    public static final int PREVIEW_HOST = 0xFF7C8594;

    private ModernTokens() {
    }
}
