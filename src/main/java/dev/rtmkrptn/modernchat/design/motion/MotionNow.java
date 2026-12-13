package dev.rtmkrptn.modernchat.design.motion;

/**
 * A design system's motion as it plays now: its motion tokens with the theme's speed and bounce
 * applied. Read it fresh each pass (see DesignSystem#motion).
 *
 * @param place     a message opening or closing its place
 * @param fade      a message fading in or out
 * @param enter     a message's arrival progress
 * @param exit      a message timing out of the closed chat
 * @param open      the chat sliding down to the input bar as it opens, and back
 * @param openShift how far it slides, in GUI pixels
 * @param scroll    the scroll glide's speed (see Motion#ease)
 * @param growIn    a new message opens its place from nothing
 */
public record MotionNow(Curve place, Curve fade, Curve enter, Curve exit, Curve open, float openShift, float scroll,
                        boolean growIn) {
}
