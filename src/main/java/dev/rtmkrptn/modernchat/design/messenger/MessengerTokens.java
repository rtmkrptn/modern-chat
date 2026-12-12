package dev.rtmkrptn.modernchat.design.messenger;

import dev.rtmkrptn.modernchat.design.Curve;
import dev.rtmkrptn.modernchat.design.MotionSpec;
import dev.rtmkrptn.modernchat.design.component.LinkPalette;

import static dev.rtmkrptn.modernchat.design.Space.*;

/** Messenger's tokens: every size, colour and speed the Messenger look uses. */
public final class MessengerTokens {
    // ---- spacing ----
    public static final int PAD_Y = S;
    public static final int PAD_X = M + S;
    /** Between two bubbles of one run. */
    public static final int GAP_JOINED = S;
    /** Between runs that are separate. */
    public static final int GAP_SEPARATE = L;
    public static final int HEAD = 8;
    /** The tail's reach and height, in GUI pixels. */
    public static final int TAIL = 3;
    public static final float TAIL_H = 6f;
    /** Chat-local x of the chat area's left edge (vanilla text starts 2px in). */
    public static final int EDGE = -S;
    /** Left edge of other players' bubbles: head, a small gap, room for the tail. */
    public static final int INCOMING_LEFT = EDGE + HEAD + S + TAIL;
    /** Left edge of plain server bubbles: room for the tail. */
    public static final int PLAIN_LEFT = EDGE + TAIL;
    /** Your own bubbles end this far from the screen's right edge, tail included (clear of the scroll bar). */
    public static final int OWN_RIGHT_INSET = 2 * S + S + S;
    /** How much narrower than the chat each kind of message wraps: room for its bubble and some air. */
    public static final int OWN_AIR = 48;
    public static final int INCOMING_AIR = 32;
    public static final int PLAIN_AIR = 8;
    public static final int SERVICE_AIR = 32;
    /** Between the end of a bubble's last line and its time. */
    public static final int TIME_GAP = M + S;
    /** Room around the time when it sits on a picture's corner. */
    public static final int TIME_ON_PICTURE = 2 * S;
    /** Stepped rounded corners, in fine pixels. */
    /** Corner roundness (see Corners): four fine-pixel steps. */
    public static final int ROUNDNESS = 4;

    // ---- colour ----
    public static final int INCOMING = 0x182533;
    public static final int OWN = 0x2B5278;
    public static final int SERVICE = 0x0E1621;
    /** Service pills are this see-through, relative to bubbles. */
    public static final float SERVICE_OPACITY = 0.7f;
    public static final int TIME = 0x7C8594;
    public static final int OWN_TIME = 0x8FB3D9;
    public static final int TIME_ON_PICTURE_TEXT = 0xFFFFFF;
    public static final int TIME_PILL = 0x000000;
    public static final int TIME_PILL_ALPHA = 150;
    /** Bubble opacity. */
    public static final float OPACITY = 0.8f;

    public static final LinkPalette LINK = new LinkPalette(0x203347, 0x6AB2F2, 0x6AB2F2, 0xFFFFFF, 0xD6E0EA, true, 255, true);
    public static final LinkPalette OWN_LINK = new LinkPalette(0x33618C, 0xA8D4FF, 0xA8D4FF, 0xFFFFFF, 0xDCE9F5, true, 255, true);
    public static final int PREVIEW_FILL = 0xFF182533;
    public static final int PREVIEW_HOST = 0xFF6AB2F2;

    // ---- motion ----
    /**
     * Messenger's motion: lively. A new bubble flies in from its sender's side (yours from the
     * right, everyone else's from the left) on a slightly bouncy spring, swinging a touch past its
     * place and back; service pills pop up from a little smaller. A bubble timing out of the
     * closed chat drifts back toward its side as it fades. Places, fades and the open-chat slide
     * glide on smooth springs.
     */
    public static final MotionSpec MOTION = new MotionSpec(Curve.spring(3f, 1f), Curve.spring(3.4f, 1f),
            Curve.spring(2.4f, 0.62f), Curve.spring(1.4f, 1f), Curve.spring(3.2f, 1f), 40 - (16 + S + 2), 16f, true);
    /** How far to the side a new bubble starts, in GUI pixels. */
    /** How far a new bubble swings past its place: the damping of the arrival spring is 1 - 0.6 * this. */
    public static final float BOUNCE = (1 - 0.62f) / 0.6f;
    public static final float FLY_IN = 40f;
    /** How far a timing-out bubble drifts toward its side. */
    public static final float DRIFT_OUT = 24f;
    /** A new pill starts at this size. */
    public static final float PILL_FROM = 0.8f;
    /** A new bubble is fully opaque once this share of the way in. */
    public static final float OPAQUE_AT = 0.6f;

    private MessengerTokens() {
    }
}
