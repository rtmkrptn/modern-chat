package dev.rtmkrptn.modernchat.design.messenger;

import dev.rtmkrptn.modernchat.design.component.LinkPalette;
import dev.rtmkrptn.modernchat.design.motion.Animations;
import dev.rtmkrptn.modernchat.design.motion.Curve;
import dev.rtmkrptn.modernchat.design.motion.MotionTokens;
import dev.rtmkrptn.modernchat.design.motion.Movement;
import dev.rtmkrptn.modernchat.design.token.BaseTokens;
import dev.rtmkrptn.modernchat.design.token.Token;
import dev.rtmkrptn.modernchat.design.token.TokenTable;

import static dev.rtmkrptn.modernchat.design.token.DesignTokens.*;

/** Messenger's tokens: every size, colour and speed the Messenger look uses. */
public final class MessengerTokens {
    // ---- shape ----
    public static final Token<Integer> TAIL = Token.px("messenger.tail", "How far a bubble's tail reaches out.");
    public static final Token<Float> TAIL_HEIGHT = Token.distance("messenger.tailHeight", "How tall a bubble's tail is.");
    public static final Token<Integer> HEAD_TO_TAIL = Token.px("messenger.headToTail", "Between a head and the tail beside it.");
    public static final Token<Integer> INCOMING_LEFT = Token.px("messenger.incomingLeft",
            "Left edge of everyone else's bubbles: past the head, with room for the tail.");
    public static final Token<Integer> PLAIN_LEFT = Token.px("messenger.plainLeft",
            "Left edge of the server's bubbles: room for the tail.");
    public static final Token<Integer> OWN_RIGHT_INSET = Token.px("messenger.ownRightInset",
            "How far your own bubbles end from the screen's right edge, tail included (clear of the scroll bar).");

    // ---- room left beside each kind of bubble ----
    public static final Token<Integer> OWN_AIR = Token.px("messenger.ownAir",
            "How much narrower than the chat your own bubbles wrap, beyond their own room.");
    public static final Token<Integer> INCOMING_AIR = Token.px("messenger.incomingAir",
            "How much narrower than the chat everyone else's bubbles wrap.");
    public static final Token<Integer> PLAIN_AIR = Token.px("messenger.plainAir",
            "How much narrower than the chat the server's bubbles wrap.");
    public static final Token<Integer> SERVICE_AIR = Token.px("messenger.serviceAir",
            "How much narrower than the chat service pills wrap.");

    // ---- time ----
    public static final Token<Integer> TIME_ON_PICTURE = Token.px("messenger.timeOnPicture",
            "Room around the time when it sits on a picture's corner.");
    public static final Token<Integer> TIME_PILL_INSET = Token.px("messenger.timePillInset",
            "How far the time's pill sits in from a picture's corner.");
    public static final Token<Integer> TIME_PILL_PAD_X = Token.px("messenger.timePillPadX", "The time pill's padding beside the time.");
    public static final Token<Integer> TIME_PILL_PAD_Y = Token.px("messenger.timePillPadY", "The time pill's padding above the time.");
    public static final Token<Integer> TIME_PILL = Token.rgb("messenger.timePill", "The pill under the time on a picture.");
    public static final Token<Integer> TIME_PILL_OPACITY = Token.opacityByte("messenger.timePillOpacity",
            "How solid the pill under the time on a picture is.");
    public static final Token<Integer> TIME_ON_PICTURE_TEXT = Token.rgb("messenger.timeOnPictureText",
            "The time's colour on a picture.");

    // ---- surfaces ----
    public static final Token<Float> SERVICE_OPACITY = Token.share("messenger.serviceOpacity",
            "How solid service pills are, as a share of bubbles' opacity.");

    // ---- motion ----
    public static final Token<Float> FLY_IN = Token.distance("messenger.flyIn", "How far to the side a new bubble starts.");
    public static final Token<Float> DRIFT_OUT = Token.distance("messenger.driftOut",
            "How far a bubble timing out of the closed chat drifts toward its side.");
    public static final Token<Float> PILL_FROM = Token.scale("messenger.pillFrom", "The size a new service pill starts at.");
    public static final Token<Float> OPAQUE_AT = Token.share("messenger.opaqueAt",
            "How far along its arrival a new message is fully solid.");

    /** The arrival spring's damping as designed: it swings a touch past its place and back. */
    private static final float ARRIVAL_DAMPING = 0.62f;

    public static final TokenTable TABLE = TokenTable.builder().from(BaseTokens.TABLE)
            .derive(EDGE, v -> -v.px(SPACE_S))
            .derive(SURFACE_PAD_X, v -> v.px(SPACE_M) + v.px(SPACE_S))
            .derive(SURFACE_PAD_Y, v -> v.px(SPACE_S))
            .derive(GAP_IN_RUN, v -> v.px(SPACE_S))
            .derive(GAP_BETWEEN, v -> v.px(SPACE_L))
            .set(ROUNDNESS, 4)
            .set(SURFACE_OPACITY, 0.8f)
            .set(SURFACE, 0x182533)
            .set(OWN_SURFACE, 0x2B5278)
            .set(TAIL, 3)
            .set(TAIL_HEIGHT, 6f)
            .derive(HEAD_TO_TAIL, v -> v.px(SPACE_S))
            .derive(INCOMING_LEFT, v -> v.px(EDGE) + v.px(HEAD) + v.px(HEAD_TO_TAIL) + v.px(TAIL))
            .derive(PLAIN_LEFT, v -> v.px(EDGE) + v.px(TAIL))
            .derive(OWN_RIGHT_INSET, v -> 2 * v.px(SPACE_S) + v.px(SPACE_S) + v.px(SPACE_S))
            .set(OWN_AIR, 48)
            .set(INCOMING_AIR, 32)
            .set(PLAIN_AIR, 8)
            .set(SERVICE_AIR, 32)
            .derive(TIME_GAP, v -> v.px(SPACE_M) + v.px(SPACE_S))
            .derive(TIME_ON_PICTURE, v -> 2 * v.px(SPACE_S))
            .derive(TIME_PILL_INSET, v -> v.px(SPACE_S))
            .derive(TIME_PILL_PAD_X, v -> v.px(SPACE_S))
            .derive(TIME_PILL_PAD_Y, v -> v.px(SPACE_XS))
            .set(TIME_PILL, 0x000000)
            .set(TIME_PILL_OPACITY, 150)
            .set(TIME_ON_PICTURE_TEXT, 0xFFFFFF)
            .set(SERVICE_OPACITY, 0.7f)
            .set(FLY_IN, 40f)
            .set(DRIFT_OUT, 24f)
            .set(PILL_FROM, 0.8f)
            .set(OPAQUE_AT, 0.6f)
            // Lively: a slightly bouncy arrival; places, fades and the open-chat slide glide on smooth springs.
            .set(PLACE, Curve.spring(3f, 1f))
            .set(FADE, Curve.spring(3.4f, 1f))
            .set(ENTER, Curve.spring(2.4f, ARRIVAL_DAMPING))
            .set(EXIT, Curve.spring(1.4f, 1f))
            .set(OPEN, Curve.spring(3.2f, 1f))
            .set(BOUNCE, MotionTokens.bounceFor(ARRIVAL_DAMPING))
            .derive(OPEN_SLIDE, v -> (float) (v.px(VANILLA_CHAT_BOTTOM)
                    - (v.px(INPUT_BAR_HEIGHT) + v.px(SPACE_S) + v.px(SCREEN_MARGIN))))
            .build();

    /**
     * A new bubble flies in from its sender's side (yours from the right, everyone else's from
     * the left); service pills pop up from a little smaller. A bubble timing out of the closed
     * chat drifts back toward its side as it fades; a pill just fades.
     */
    public static final Animations ANIMATIONS = new Animations(
            new Animations.ByRole(new Movement.FlyFromSide(FLY_IN, OPAQUE_AT), new Movement.FlyFromSide(FLY_IN, OPAQUE_AT),
                    new Movement.FlyFromSide(FLY_IN, OPAQUE_AT), new Movement.Pop(PILL_FROM, OPAQUE_AT)),
            new Animations.ByRole(new Movement.DriftToSide(DRIFT_OUT), new Movement.DriftToSide(DRIFT_OUT),
                    new Movement.DriftToSide(DRIFT_OUT), new Movement.Still()));

    public static final LinkPalette LINK = new LinkPalette(0x203347, 0x6AB2F2, 0x6AB2F2, 0xFFFFFF, 0xD6E0EA, true, 255, true);
    public static final LinkPalette OWN_LINK = new LinkPalette(0x33618C, 0xA8D4FF, 0xA8D4FF, 0xFFFFFF, 0xDCE9F5, true, 255, true);
    public static final int PREVIEW_FILL = 0xFF182533;
    public static final int PREVIEW_HOST = 0xFF6AB2F2;

    private MessengerTokens() {
    }
}
