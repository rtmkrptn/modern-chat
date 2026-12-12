package dev.rtmkrptn.modernchat.design.modern;

import dev.rtmkrptn.modernchat.design.Curve;
import dev.rtmkrptn.modernchat.design.MotionSpec;
import dev.rtmkrptn.modernchat.design.component.LinkPalette;

import static dev.rtmkrptn.modernchat.design.Space.*;

/** Modern's tokens: every size, colour and speed the Modern look uses. */
public final class ModernTokens {
    // ---- spacing ----
    /** Card padding above the first line box and below the last (3px around the letters). */
    public static final int PAD_Y = S;
    /** Card padding left and right. */
    public static final int PAD_X = M;
    /** A 1px divider with S of card on each side, between messages joined in one card. */
    public static final int GAP_JOINED = S + XS + S;
    /** Between cards that are separate. */
    public static final int GAP_SEPARATE = L;
    public static final int HEAD = 8;
    /** Chat-local x of the chat area's left edge (vanilla text starts 2px in): the cards' left edge. */
    public static final int EDGE = -S;
    /** Text start for messages with a head: card padding, head, then a medium gap. */
    /** Text start for other messages: just the card padding. */
    /** Space between a card's first line and its time. */
    public static final int TIME_GAP = L;
    /** Stepped corners, in fine pixels: two in, then one. */
    /** Corner roundness (see Corners): two fine-pixel steps. */
    public static final int ROUNDNESS = 2;
    /** Edge bar width in fine pixels: your own cards get the wider one. */
    public static final int BAR = 1;
    public static final int OWN_BAR = 2;

    // ---- colour ----
    public static final int CARD = 0x14171D;
    public static final int OWN_CARD = 0x16273F;
    public static final int OWN_ACCENT = 0x5B8CFF;
    public static final int DIVIDER = 0x2A303A;
    public static final int OWN_DIVIDER = 0x2A4466;
    public static final int TIME = 0x7C8594;
    public static final int OWN_TIME = 0x8FB3D9;
    /** A card is this much more opaque than vanilla's chat background setting, up to MAX_OPACITY. */
    /** Card opacity. */
    public static final float OPACITY = 0.75f;
    /** Other players' edge bars are a little see-through (0 to 255). */
    public static final int BAR_ALPHA = 200;

    public static final LinkPalette LINK = new LinkPalette(0x1E232C, 0x5B8CFF, 0x7C8594, 0xFFFFFF, 0xB8C0CC, true, 255, true);
    public static final LinkPalette OWN_LINK = new LinkPalette(0x22385A, 0x8FB3FF, 0x8FB3D9, 0xFFFFFF, 0xC4D4EA, true, 255, true);
    public static final int PREVIEW_BORDER = 0xFF2A303A;
    public static final int PREVIEW_FILL = 0xFF14171D;
    public static final int PREVIEW_HOST = 0xFF7C8594;

    // ---- motion ----
    /**
     * Modern's motion: snappy. Places and fades most of the way in a tenth of a second; a new card
     * opens its place and fades in where it is; a timed-out card fades where it is, then its place closes; open chat slides down to just above the input bar
     * (vanilla's chat bottom is 40px up; the bar is 16px, S over the edge).
     */
    public static final MotionSpec MOTION = new MotionSpec(Curve.ease(30f), Curve.ease(30f), Curve.ease(30f),
            Curve.ease(7f), Curve.ease(30f), 40 - (16 + S + 2), 16f, true);

    private ModernTokens() {
    }
}
