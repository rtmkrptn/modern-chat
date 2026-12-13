package dev.rtmkrptn.modernchat.design.motion;

import dev.rtmkrptn.modernchat.element.Role;

/**
 * A design system's message animations, each its own element: how a message moves as it arrives
 * ({@code enter}) and as it times out of the closed chat ({@code exit}), by its role. How fast
 * they play and how the other things glide (places, fades, the chat opening, scrolling) are the
 * motion tokens (see DesignTokens).
 */
public record Animations(ByRole enter, ByRole exit) {
    /** One movement for each role a message can have. */
    public record ByRole(Movement own, Movement other, Movement server, Movement service) {
        /** The same movement for every role. */
        public static ByRole all(Movement movement) {
            return new ByRole(movement, movement, movement, movement);
        }

        public Movement of(Role role) {
            return switch (role) {
                case OWN -> own;
                case OTHER -> other;
                case SERVER -> server;
                case SERVICE -> service;
            };
        }
    }

    /** Nothing moves: messages fade in and out in their place. */
    public static Animations still() {
        return new Animations(ByRole.all(new Movement.Still()), ByRole.all(new Movement.Still()));
    }
}
