package dev.rtmkrptn.modernchat.element;

import java.util.List;

/**
 * A picture, GIF or another mod's media (a video), as a module hands it to a design system:
 * its shape, whether it has a surface behind it, and what is shown over it. The pixels are the
 * media's own; everything around and over them is the design system's.
 *
 * @param shape    the media's outline
 * @param framing  whether it sits in its message's surface or bare, on nothing
 * @param overlays what is shown over it, drawn by the design system
 */
public record Media(Shape shape, Framing framing, List<Overlay> overlays) {
    public enum Shape {
        /** A rectangle: pictures, GIFs. */
        RECT,
        /** A circle filling its square: round videos. */
        CIRCLE
    }

    public enum Framing {
        /** In its message's bubble or card. */
        IN_SURFACE,
        /** As it is: no bubble or card behind its message. */
        BARE
    }

    /** Something shown over media to say what it is doing. */
    public sealed interface Overlay {
    }

    /** How far it has played, from 0 to 1. */
    public record Progress(float share) implements Overlay {
    }

    /** It moves: an animated picture, a GIF. */
    public record Animated() implements Overlay {
    }

    /** A small sign of its state. */
    public record Badge(Kind kind) implements Overlay {
        public enum Kind {
            /** Playing with sound. */
            SOUND_ON,
            /** Playing without sound; a click plays it with sound. */
            SOUND_OFF
        }
    }

    /** Plain media: a rectangle in its surface, nothing over it. */
    public static final Media PLAIN = new Media(Shape.RECT, Framing.IN_SURFACE, List.of());
}
