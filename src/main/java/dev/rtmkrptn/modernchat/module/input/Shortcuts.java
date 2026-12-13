package dev.rtmkrptn.modernchat.module.input;

import com.mojang.blaze3d.platform.InputConstants;
import dev.rtmkrptn.modernchat.api.ChatActions;
import dev.rtmkrptn.modernchat.compat.Mc;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.input.KeyEvent;

/**
 * Runs the buttons' shortcuts in open chat. It sits where the game first sees a key (see
 * KeyboardHandlerMixin), before the chat screen, its text box and the game's key mappings, so the
 * rules hold whatever else listens:
 * <ul>
 *   <li>Only in open chat. There the game's own key mappings do not fire, so a shortcut and a
 *       game key never both answer one press. In the game, keys are the game's (see ChatActions).</li>
 *   <li>A key that runs a shortcut belongs to it until it is let go. Its repeats do not run the
 *       action again, and the character it would type (⌥R types "®" on a Mac) reaches neither the
 *       text box nor, if the action closed chat, the game: a held key cannot start something
 *       there either. Its release goes on as usual.</li>
 *   <li>Shortcuts that would take a text box's own keys cannot be set (see {@link Shortcut#refusal}),
 *       and two buttons cannot share one (see {@link InputActions#takenBy}), so a press means one thing.</li>
 * </ul>
 */
public final class Shortcuts {
    private static final int NONE = InputConstants.UNKNOWN.getValue();
    /** The key that ran a shortcut and is not let go yet. */
    private static int heldKey = NONE;

    private Shortcuts() {
    }

    /** A key event as the game gets it ({@code action}: press, repeat or release). True: it is used up here. */
    public static boolean onKey(int action, KeyEvent event) {
        if (heldKey != NONE && !stillDown()) heldKey = NONE;
        if (heldKey != NONE && event.key() == heldKey) {
            if (action == InputConstants.RELEASE) {
                heldKey = NONE;
                return false;
            }
            return true;
        }
        if (action != InputConstants.PRESS) return false;
        if (!(Mc.screen() instanceof ChatScreen screen) || !(screen instanceof InputBar.Holder holder)) return false;
        InputBar bar = holder.modernchat$inputBar();
        if (bar == null) return false;
        Shortcut pressed = Shortcut.of(event);
        if (pressed.refusal() != null) return false;
        ChatActions.Action target = InputActions.takenBy(pressed, null);
        if (target == null) return false;
        heldKey = event.key();
        bar.runFromShortcut(target);
        return true;
    }

    /** A typed character. True: it comes from a key a shortcut holds, and is dropped. */
    public static boolean onChar() {
        if (heldKey != NONE && !stillDown()) heldKey = NONE;
        return heldKey != NONE;
    }

    /** Whether the held key is still down: if its release was missed (the window lost focus), it is let go. */
    private static boolean stillDown() {
        return dev.rtmkrptn.modernchat.compat.Mc.isKeyDown(heldKey);
    }
}
