package dev.rtmkrptn.modernchat.element;

/**
 * Media kept on screen under the closed chat (the dock), after open chat showed it.
 *
 * @param media  what it is
 * @param column GUI x where open chat showed it, so it stays in that column
 */
public record DockItem(Media media, float column) {
}
