package dev.rtmkrptn.modernchat.design;

/**
 * How a message is moved, scaled and faded while it arrives or leaves, on top of its place.
 *
 * @param dx     sideways, GUI pixels (right is positive)
 * @param dy     down, GUI pixels
 * @param scale  around {@code pivotX} and the message's middle
 * @param alpha  multiplies its opacity
 * @param pivotX chat-local x the scale is around
 */
public record MessagePose(float dx, float dy, float scale, float alpha, float pivotX) {
    public static final MessagePose REST = new MessagePose(0, 0, 1, 1, 0);

    public boolean moves() {
        return dx != 0 || dy != 0 || scale != 1;
    }
}
