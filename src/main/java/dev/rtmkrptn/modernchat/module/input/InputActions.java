package dev.rtmkrptn.modernchat.module.input;

import com.mojang.blaze3d.platform.InputConstants;
import dev.rtmkrptn.modernchat.api.ChatActions;
import dev.rtmkrptn.modernchat.config.ModernChatConfig;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The player's arrangement of the input bar's buttons: which are in the bar and in what order,
 * and each button's shortcut in open chat. The one place that reads and writes it.
 */
public final class InputActions {
    /** Shortcuts the buttons have until the player changes them. */
    private static final Map<String, Shortcut> DEFAULT_SHORTCUTS = new LinkedHashMap<>();

    static {
        DEFAULT_SHORTCUTS.put(BuiltInActions.CLIPBOARD, new Shortcut(InputConstants.KEY_V, true, false, true));
    }

    private InputActions() {
    }

    // ---- the bar ------------------------------------------------------------------------------

    /**
     * The bar's buttons, left to right, by id: only registered ones. A button not seen before that
     * asks for the bar goes in front, once; after that it stays where the player puts it.
     */
    public static List<String> bar() {
        ModernChatConfig config = ModernChatConfig.get();
        boolean changed = false;
        List<String> bar = config.inputBar == null ? defaults() : new ArrayList<>(config.inputBar);
        int front = 0;
        for (ChatActions.Action action : ChatActions.all()) {
            if (config.knownActions.contains(action.id())) continue;
            config.knownActions.add(action.id());
            changed = true;
            if (config.inputBar != null && action.inBarByDefault() && !bar.contains(action.id())) bar.add(front++, action.id());
        }
        if (config.inputBar != null && front > 0) config.inputBar = new ArrayList<>(bar);
        if (changed) ModernChatConfig.save();
        bar.removeIf(id -> ChatActions.get(id) == null);
        return bar;
    }

    /** As Modern Chat and other mods suggest: other mods' buttons first, then Modern Chat's own. */
    private static List<String> defaults() {
        List<String> mods = new ArrayList<>(), own = new ArrayList<>();
        for (ChatActions.Action action : ChatActions.all()) {
            if (!action.inBarByDefault()) continue;
            (BuiltInActions.isBuiltIn(action.id()) ? own : mods).add(action.id());
        }
        mods.addAll(own);
        return mods;
    }

    /** Puts {@code id} into the bar at {@code index} (moving it if it is there already). */
    public static void putInBar(String id, int index) {
        List<String> bar = new ArrayList<>(bar());
        int was = bar.indexOf(id);
        if (was >= 0) {
            bar.remove(was);
            if (was < index) index--;
        }
        bar.add(Math.clamp(index, 0, bar.size()), id);
        saveBar(bar);
    }

    /** Takes {@code id} out of the bar: it waits in the shade. */
    public static void takeFromBar(String id) {
        List<String> bar = new ArrayList<>(bar());
        if (bar.remove(id)) saveBar(bar);
    }

    private static void saveBar(List<String> bar) {
        ModernChatConfig.get().inputBar = bar;
        ModernChatConfig.save();
    }

    /** Buttons for the shade: those that did not fit in the bar first, then the ones not in it. */
    public static List<ChatActions.Action> shade(List<String> overflow) {
        List<ChatActions.Action> shade = new ArrayList<>();
        for (String id : overflow) {
            ChatActions.Action action = ChatActions.get(id);
            if (action != null) shade.add(action);
        }
        List<String> bar = bar();
        for (ChatActions.Action action : ChatActions.all()) {
            if (!bar.contains(action.id())) shade.add(action);
        }
        return shade;
    }

    // ---- shortcuts ----------------------------------------------------------------------------

    /** The shortcut that runs {@code id} in open chat, or null. */
    public static @Nullable Shortcut shortcut(String id) {
        Map<String, String> saved = ModernChatConfig.get().chatShortcuts;
        if (saved.containsKey(id)) return Shortcut.parse(saved.get(id));
        return DEFAULT_SHORTCUTS.get(id);
    }

    /** Sets or (null) clears {@code id}'s shortcut. Check {@link #takenBy} first. */
    public static void setShortcut(String id, @Nullable Shortcut shortcut) {
        ModernChatConfig.get().chatShortcuts.put(id, shortcut == null ? "" : shortcut.save());
        ModernChatConfig.save();
    }

    /** The registered button other than {@code except} whose shortcut is {@code shortcut}, or null. */
    public static ChatActions.@Nullable Action takenBy(Shortcut shortcut, @Nullable String except) {
        for (ChatActions.Action action : ChatActions.all()) {
            if (action.id().equals(except)) continue;
            if (shortcut.equals(shortcut(action.id()))) return action;
        }
        return null;
    }
}
