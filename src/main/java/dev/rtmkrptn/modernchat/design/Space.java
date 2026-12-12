package dev.rtmkrptn.modernchat.design;

/**
 * The spacing scale every design system builds from, in GUI pixels: XS for details, S for things
 * that belong together, M inside a card, L between things that are separate. Each system picks
 * its own paddings and gaps from these in its tokens.
 */
public final class Space {
    public static final int XS = 1;
    public static final int S = 2;
    public static final int M = 4;
    public static final int L = 8;

    private Space() {
    }
}
