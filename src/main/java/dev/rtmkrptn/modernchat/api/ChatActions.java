package dev.rtmkrptn.modernchat.api;

import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Buttons for the chat input bar. A mod registers an {@link Action}: what it is called, its icon,
 * its state now and what it does. The player decides where it goes: in the bar, or in the shade
 * behind "more", and which shortcut runs it in open chat. Modern Chat draws it in the chat style.
 *
 * <p>Keys: an action's key in the game is an ordinary {@link KeyMapping}, in the game's
 * Controls, so the game shows clashes with other keys there. Whoever registered that mapping
 * reads it; Modern Chat only names it next to the button. In open chat, where the game's key
 * mappings do not fire, Modern Chat runs the player's shortcut for the button.
 */
public final class ChatActions {
    private static final Map<String, Action> ACTIONS = new LinkedHashMap<>();

    private ChatActions() {
    }

    /** How a button shows its icon: a shape on a 16 by 16 grid, or a short text (a letter, an emoji). */
    public sealed interface Icon permits Icon.Shape, Icon.Glyph {
        /**
         * {@code filled} answers for the middle of each cell of a 16 by 16 grid (x and y from 0 to
         * 16). The chat style colours it. {@code id} names the shape: same id, same shape.
         */
        record Shape(String id, Mask filled) implements Icon {
        }

        /** One or two characters drawn as text; an emoji shows in colour. */
        record Glyph(String text) implements Icon {
        }

        @FunctionalInterface
        interface Mask {
            boolean filled(float x, float y);
        }
    }

    /** What a button shows about its action now. */
    public enum State {
        /** It can be used. */
        READY,
        /** It is on or running now (recording, say): the style marks it. */
        ACTIVE,
        /** It cannot be used here (say, the server hides coordinates). */
        UNAVAILABLE
    }

    /** What an action can do with the chat it is run from. */
    public interface Host {
        /** The text in the input box now; empty without open chat. */
        String text();

        /** Types {@code text} at the cursor; without open chat, opens it with the text. */
        void insert(String text);

        /** Replaces the input box's text; without open chat, opens it with the text. */
        void setText(String text);

        /** Sends {@code text} as if typed and sent: a command when it starts with "/". */
        void send(String text);

        /** Whether this is open chat (false: run by a key in the game). */
        boolean chatOpen();
    }

    /** One button. */
    public interface Action {
        /** Unique and stable, as "modid:name": the player's layout and shortcuts are saved by it. */
        String id();

        /** Short name under the icon in the shade, and the button's narration. */
        Component label();

        /** Shown on hover; the label by default. */
        default Component tooltip() {
            return label();
        }

        Icon icon();

        default State state() {
            return State.READY;
        }

        /** Runs the action; {@code host} is the open chat or the game. Not called while UNAVAILABLE. */
        void run(Host host);

        /** The action's key in the game, if it has one: shown with the button. Read by whoever registered it. */
        default @Nullable KeyMapping gameKey() {
            return null;
        }

        /** Whether the button starts in the bar for a player who has not arranged it; otherwise in the shade. */
        default boolean inBarByDefault() {
            return false;
        }
    }

    /** Adds {@code action}, or replaces the one with its id. Client thread. */
    public static void register(Action action) {
        ACTIONS.put(action.id(), action);
    }

    /** Takes the action with {@code id} away (a player's own button they deleted). */
    public static void unregister(String id) {
        ACTIONS.remove(id);
    }

    public static @Nullable Action get(String id) {
        return ACTIONS.get(id);
    }

    /** Every action, in the order they were registered. */
    public static List<Action> all() {
        return Collections.unmodifiableList(new ArrayList<>(ACTIONS.values()));
    }
}
