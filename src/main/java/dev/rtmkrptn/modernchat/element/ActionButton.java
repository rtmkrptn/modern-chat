package dev.rtmkrptn.modernchat.element;

import dev.rtmkrptn.modernchat.api.ChatActions;
import org.jspecify.annotations.Nullable;

/**
 * A button of the input bar or its shade, as the design system draws it: what it shows, not where
 * its action lives.
 *
 * @param label    its name, shown under the icon in the shade
 * @param shortcut its shortcut in open chat as the player reads it, or null
 * @param edit     what arranging the buttons offers on it
 */
public record ActionButton(ChatActions.Icon icon, ChatActions.State state, boolean hovered, Edit edit,
                           String label, @Nullable String shortcut) {
    public enum Edit {
        /** Not arranging. */
        NONE,
        /** Arranging: it is in the bar and can leave it. */
        REMOVABLE,
        /** Arranging: it is in the shade and can go into the bar. */
        ADDABLE,
        /** Arranging: makes a new button of the player's own. */
        NEW,
        /** Being dragged: where it was stays marked. */
        LIFTED
    }
}
