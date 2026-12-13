package dev.rtmkrptn.modernchat.element;

/** Who a message is from, as far as how it looks goes. */
public enum Role {
    /** You. */
    OWN,
    /** Another player. */
    OTHER,
    /** The server or the game, as plain text. */
    SERVER,
    /** A short note about what happened: joins, deaths, command replies. */
    SERVICE
}
