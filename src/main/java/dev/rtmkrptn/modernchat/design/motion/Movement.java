package dev.rtmkrptn.modernchat.design.motion;

import dev.rtmkrptn.modernchat.design.token.Token;
import dev.rtmkrptn.modernchat.design.token.Values;

/**
 * How a message moves while it arrives or leaves: one animation element of a design system. Its
 * distances and timings are tokens, so a theme can retune it; the progress comes from the
 * system's curves (see {@link Animations}).
 */
public sealed interface Movement {
    /**
     * The pose at {@code progress}: arriving, 0 (just arrived) to 1 (in place; a bouncy curve may
     * pass 1 a little); leaving, 0 (in place) to 1 (gone). Must be {@link MessagePose#REST} in place.
     */
    MessagePose pose(float progress, Subject subject, Values values);

    /** Where a message is, for movements that go toward a side or grow around its middle. */
    record Subject(float side, float centerX) {
        /** {@code side}: +1 for your own messages (the right), -1 for everyone else's. */
        public static Subject of(boolean own, float centerX) {
            return new Subject(own ? 1 : -1, centerX);
        }
    }

    /** Doesn't move: the message just fades in its place. */
    record Still() implements Movement {
        @Override
        public MessagePose pose(float progress, Subject subject, Values values) {
            return MessagePose.REST;
        }
    }

    /** Comes in from its sender's side, starting {@code distance} away, solid once {@code opaqueAt} of the way. */
    record FlyFromSide(Token<Float> distance, Token<Float> opaqueAt) implements Movement {
        @Override
        public MessagePose pose(float progress, Subject subject, Values values) {
            if (progress == 1) return MessagePose.REST;
            float away = 1 - progress;
            float alpha = Math.clamp(progress / values.number(opaqueAt), 0, 1);
            return new MessagePose(subject.side() * away * values.number(distance), 0, 1, alpha, 0);
        }
    }

    /** Grows from {@code fromScale} of its size around its middle, solid once {@code opaqueAt} of the way. */
    record Pop(Token<Float> fromScale, Token<Float> opaqueAt) implements Movement {
        @Override
        public MessagePose pose(float progress, Subject subject, Values values) {
            if (progress == 1) return MessagePose.REST;
            float away = 1 - progress;
            float scale = 1 - (1 - values.number(fromScale)) * away;
            float alpha = Math.clamp(progress / values.number(opaqueAt), 0, 1);
            return new MessagePose(0, 0, scale, alpha, subject.centerX());
        }
    }

    /** Rises {@code distance} into its place from below as it fades in. */
    record Rise(Token<Float> distance) implements Movement {
        @Override
        public MessagePose pose(float progress, Subject subject, Values values) {
            if (progress >= 1) return MessagePose.REST;
            return new MessagePose(0, (1 - progress) * values.number(distance), 1, Math.clamp(progress, 0, 1), 0);
        }
    }

    /** Drifts {@code distance} toward its sender's side on the way out. */
    record DriftToSide(Token<Float> distance) implements Movement {
        @Override
        public MessagePose pose(float progress, Subject subject, Values values) {
            if (progress == 0) return MessagePose.REST;
            return new MessagePose(subject.side() * progress * values.number(distance), 0, 1, 1, 0);
        }
    }
}
