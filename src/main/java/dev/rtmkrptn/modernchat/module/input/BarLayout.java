package dev.rtmkrptn.modernchat.module.input;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;

/** Which of the bar's buttons fit beside the text box: in order, as many as there is room for. */
public final class BarLayout {
    private BarLayout() {
    }

    /**
     * @param shown    the buttons that fit, left to right
     * @param overflow those that do not, in order: they wait in the shade
     */
    public record Fit(List<String> shown, List<String> overflow) {
    }

    /**
     * Fits {@code ids} (left to right) into {@code room} pixels, with {@code gap} between buttons
     * and room kept for "more", which is always there ({@code moreWidth}).
     */
    public static Fit fit(List<String> ids, ToIntFunction<String> width, int moreWidth, int gap, int room) {
        List<String> shown = new ArrayList<>(), overflow = new ArrayList<>();
        int used = moreWidth;
        for (String id : ids) {
            int next = used + gap + width.applyAsInt(id);
            if (overflow.isEmpty() && next <= room) {
                shown.add(id);
                used = next;
            } else {
                overflow.add(id);
            }
        }
        return new Fit(shown, overflow);
    }
}
