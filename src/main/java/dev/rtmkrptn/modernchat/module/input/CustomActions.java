package dev.rtmkrptn.modernchat.module.input;

import com.mojang.blaze3d.platform.InputConstants;
import dev.rtmkrptn.modernchat.api.ChatActions;
import dev.rtmkrptn.modernchat.config.CustomButton;
import dev.rtmkrptn.modernchat.config.ModernChatConfig;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The player's own buttons (see {@link CustomButton}) as actions of the input bar, and their keys
 * in the game. The game registers key mappings once, at start, so Modern Chat keeps a fixed set
 * of them for own buttons ("Own button 1" and on, in Controls); a button takes a free one when the
 * player asks. Modern Chat registered them, so it alone reads them.
 */
public final class CustomActions {
    /** How many own buttons can have a key in the game. */
    public static final int GAME_KEYS = 9;
    private static final String PREFIX = "custom:";
    private static final KeyMapping[] KEYS = new KeyMapping[GAME_KEYS];
    private static final Set<String> REGISTERED = new HashSet<>();

    private CustomActions() {
    }

    /** At start: the game keys for own buttons, unbound until the player binds them. */
    public static void registerKeys(KeyMapping.Category category) {
        for (int i = 0; i < GAME_KEYS; i++) {
            KEYS[i] = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                    "key.modernchat.own_button." + (i + 1), InputConstants.UNKNOWN.getValue(), category));
        }
    }

    /** Makes the registered actions match the config: after loading it and after each change. */
    public static void sync() {
        for (String id : REGISTERED) ChatActions.unregister(id);
        REGISTERED.clear();
        for (CustomButton button : ModernChatConfig.get().customButtons) {
            ChatActions.register(new Own(button));
            REGISTERED.add(button.id);
        }
    }

    /** A new, empty button (not saved until {@link #save}). */
    public static CustomButton create() {
        CustomButton button = new CustomButton();
        int n = 1;
        Set<String> taken = new HashSet<>();
        for (CustomButton b : ModernChatConfig.get().customButtons) taken.add(b.id);
        while (taken.contains(PREFIX + n)) n++;
        button.id = PREFIX + n;
        return button;
    }

    /** Saves {@code button}, new or changed. */
    public static void save(CustomButton button) {
        List<CustomButton> all = ModernChatConfig.get().customButtons;
        all.removeIf(b -> b.id.equals(button.id));
        all.add(button);
        ModernChatConfig.save();
        sync();
    }

    /** Deletes {@code id}: from the bar, its shortcut and its game key go with it. */
    public static void delete(String id) {
        ModernChatConfig config = ModernChatConfig.get();
        config.customButtons.removeIf(b -> b.id.equals(id));
        config.chatShortcuts.remove(id);
        if (config.inputBar != null) config.inputBar.remove(id);
        config.knownActions.remove(id);
        ModernChatConfig.save();
        sync();
    }

    public static @Nullable CustomButton find(String id) {
        for (CustomButton b : ModernChatConfig.get().customButtons) if (b.id.equals(id)) return b;
        return null;
    }

    public static boolean isOwn(String id) {
        return id.startsWith(PREFIX);
    }

    /** A game key no own button has, or -1 when all are taken. */
    public static int freeGameKey() {
        Set<Integer> taken = new HashSet<>();
        for (CustomButton b : ModernChatConfig.get().customButtons) taken.add(b.gameKey);
        for (int i = 0; i < GAME_KEYS; i++) if (!taken.contains(i)) return i;
        return -1;
    }

    public static @Nullable KeyMapping gameKey(int index) {
        return index >= 0 && index < GAME_KEYS ? KEYS[index] : null;
    }

    /** Every client tick: own buttons whose game key was pressed run, as from the game. */
    public static void tick(Minecraft mc) {
        for (CustomButton button : ModernChatConfig.get().customButtons) {
            KeyMapping key = gameKey(button.gameKey);
            if (key == null) continue;
            while (key.consumeClick()) {
                if (mc.player != null && !button.text.isBlank()) new Own(button).run(GameHost.INSTANCE);
            }
        }
    }

    /** One own button as an action. */
    private record Own(CustomButton button) implements ChatActions.Action {
        @Override
        public String id() {
            return button.id;
        }

        @Override
        public Component label() {
            return Component.literal(button.label.isBlank() ? button.text : button.label);
        }

        @Override
        public Component tooltip() {
            if (button.label.isBlank()) return Component.literal(button.text);
            return Component.literal(button.label + "\n" + button.text);
        }

        @Override
        public ChatActions.Icon icon() {
            String icon = button.icon.isBlank() ? initial(label().getString()) : Glyphs.first(button.icon);
            return new ChatActions.Icon.Glyph(icon);
        }

        @Override
        public ChatActions.State state() {
            return button.text.isBlank() ? ChatActions.State.UNAVAILABLE : ChatActions.State.READY;
        }

        @Override
        public void run(ChatActions.Host host) {
            if (button.send) host.send(button.text);
            else host.insert(button.text);
        }

        @Override
        public @Nullable KeyMapping gameKey() {
            return CustomActions.gameKey(button.gameKey);
        }

        @Override
        public boolean inBarByDefault() {
            return true;
        }

        /** The first letter of {@code label}, past a leading "/". */
        private static String initial(String label) {
            String s = label.startsWith("/") ? label.substring(1) : label;
            if (s.isBlank()) return "?";
            return new String(Character.toChars(s.codePointAt(0))).toUpperCase(java.util.Locale.ROOT);
        }
    }
}
