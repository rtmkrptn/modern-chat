package dev.rtmkrptn.modernchat.module.input;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.input.KeyEvent;
import org.jspecify.annotations.Nullable;

import java.util.Locale;
import java.util.Set;

/**
 * A shortcut in open chat: a key with modifiers. {@code primary} is Cmd on a Mac and Ctrl
 * elsewhere. The key is the game's key code, the key's place on the keyboard, so a shortcut works
 * the same with any keyboard layout.
 */
public record Shortcut(int key, boolean primary, boolean alt, boolean shift) {
    /** Keys a text box moves and edits with, whatever the modifiers: never a shortcut. */
    private static final Set<Integer> EDITING_KEYS = Set.of(
            InputConstants.KEY_LEFT, InputConstants.KEY_RIGHT, InputConstants.KEY_UP, InputConstants.KEY_DOWN,
            InputConstants.KEY_HOME, InputConstants.KEY_END, InputConstants.KEY_PAGEUP, InputConstants.KEY_PAGEDOWN,
            InputConstants.KEY_BACKSPACE, InputConstants.KEY_DELETE, InputConstants.KEY_RETURN,
            InputConstants.KEY_NUMPADENTER, InputConstants.KEY_ESCAPE, InputConstants.KEY_TAB);
    /** With the primary modifier: select all, copy, cut, undo and redo. Paste too, but not with Shift. */
    private static final Set<Integer> EDITING_LETTERS = Set.of(
            InputConstants.KEY_A, InputConstants.KEY_C, InputConstants.KEY_X, InputConstants.KEY_Z, InputConstants.KEY_Y);
    private static final Set<Integer> MODIFIER_KEYS = Set.of(
            InputConstants.KEY_LSHIFT, InputConstants.KEY_RSHIFT, InputConstants.KEY_LCONTROL, InputConstants.KEY_RCONTROL,
            InputConstants.KEY_LALT, InputConstants.KEY_RALT, InputConstants.getKey("key.keyboard.left.win").getValue(), InputConstants.getKey("key.keyboard.right.win").getValue());

    /** The shortcut a key press makes. */
    public static Shortcut of(KeyEvent event) {
        return new Shortcut(event.key(), event.hasControlDownWithQuirk() || event.hasControlDown(),
                event.hasAltDown(), event.hasShiftDown());
    }

    /** Why this cannot be a shortcut (a translation key under "shortcut."), or null if it can. */
    public @Nullable String refusal() {
        if (MODIFIER_KEYS.contains(key) || key == InputConstants.UNKNOWN.getValue()) return "shortcut.needs_key";
        // Without Ctrl/Cmd or Alt a key types a letter.
        if (!primary && !alt) return "shortcut.needs_modifier";
        if (EDITING_KEYS.contains(key)) return "shortcut.editing";
        if (primary && EDITING_LETTERS.contains(key)) return "shortcut.editing";
        if (primary && key == InputConstants.KEY_V && !shift) return "shortcut.editing";
        return null;
    }

    /** As saved in the config: "primary+alt+shift+86". */
    public String save() {
        return (primary ? "primary+" : "") + (alt ? "alt+" : "") + (shift ? "shift+" : "") + key;
    }

    /** A saved shortcut, or null for none or one that does not read. */
    public static @Nullable Shortcut parse(@Nullable String saved) {
        if (saved == null || saved.isBlank()) return null;
        boolean primary = false, alt = false, shift = false;
        String[] parts = saved.toLowerCase(Locale.ROOT).split("\\+");
        for (int i = 0; i < parts.length - 1; i++) {
            switch (parts[i]) {
                case "primary" -> primary = true;
                case "alt" -> alt = true;
                case "shift" -> shift = true;
                default -> {
                    return null;
                }
            }
        }
        try {
            return new Shortcut(Integer.parseInt(parts[parts.length - 1]), primary, alt, shift);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** As the player reads it: "Ctrl+Shift+V", or "⌘⇧V" on a Mac. */
    public String display() {
        boolean mac = net.minecraft.util.Util.getPlatform() == net.minecraft.util.Util.OS.OSX;
        String name = dev.rtmkrptn.modernchat.compat.Mc.keyboardKey(key).getDisplayName().getString();
        if (name.length() == 1) name = name.toUpperCase(Locale.ROOT);
        // Words, not ⌘⌥⇧: the game's font draws those symbols too small to read.
        return (primary ? (mac ? "Cmd+" : "Ctrl+") : "") + (alt ? (mac ? "Option+" : "Alt+") : "") + (shift ? "Shift+" : "") + name;
    }
}
