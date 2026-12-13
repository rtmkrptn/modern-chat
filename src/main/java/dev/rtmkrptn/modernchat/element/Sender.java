package dev.rtmkrptn.modernchat.element;

import org.jspecify.annotations.Nullable;

import java.util.UUID;

/**
 * The player a message is from.
 *
 * @param id     their UUID, when the game said
 * @param name   their name as written
 * @param accent their colour: the one the server gave the name, or one picked from the name
 */
public record Sender(@Nullable UUID id, @Nullable String name, int accent) {
}
