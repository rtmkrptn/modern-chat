package dev.rtmkrptn.modernchat.element;

/**
 * A message's place in a run of messages from one player, moments apart, that share a card or
 * belong together as bubbles.
 *
 * @param joinedAbove     it continues an older message's run
 * @param joinedBelow     a newer message continues its run
 * @param first           it starts the run
 * @param firstLineWidth  width of the run's first line (a card's time goes after it)
 * @param widest          width of the run's widest message
 */
public record Run(boolean joinedAbove, boolean joinedBelow, boolean first, int firstLineWidth, int widest) {
}
