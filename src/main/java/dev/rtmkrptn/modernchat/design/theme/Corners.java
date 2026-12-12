package dev.rtmkrptn.modernchat.design.theme;

/** Roundness levels as stepped pixel-art corners: how far each row from the edge is inset, in fine pixels. */
public final class Corners {
    private static final int[][] STEPS = {
            {}, {1}, {2, 1}, {3, 1, 1}, {4, 2, 1, 1}, {5, 3, 2, 1, 1}, {6, 4, 2, 2, 1, 1}
    };
    public static final int MAX = STEPS.length - 1;

    private Corners() {
    }

    public static int[] of(int roundness) {
        return STEPS[Math.clamp(roundness, 0, MAX)];
    }
}
