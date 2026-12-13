package dev.rtmkrptn.modernchat.module.input;

import dev.rtmkrptn.modernchat.Lang;
import dev.rtmkrptn.modernchat.ModernChatClient;
import dev.rtmkrptn.modernchat.api.ChatActions;
import dev.rtmkrptn.modernchat.chat.ChatIcons;
import dev.rtmkrptn.modernchat.coords.CoordinateShare;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;
import java.util.function.Supplier;

/** Modern Chat's own buttons: emoji, clipboard history, coordinates and settings. */
public final class BuiltInActions {
    public static final String EMOJI = "modernchat:emoji";
    public static final String CLIPBOARD = "modernchat:clipboard";
    public static final String COORDS = "modernchat:coords";
    public static final String SETTINGS = "modernchat:settings";

    private BuiltInActions() {
    }

    public static boolean isBuiltIn(String id) {
        return id.startsWith("modernchat:");
    }

    /** Registers them, in the bar's order. The game keys are the ones Modern Chat reads itself. */
    public static void register(@Nullable KeyMapping clipboardKey, @Nullable KeyMapping coordsKey) {
        ChatActions.register(new BuiltIn(EMOJI, ChatIcons.Icon.EMOJI, "toolbar.emoji", "toolbar.emoji.tip", null,
                () -> ChatActions.State.READY, chat -> chat.popups().toggleEmoji().accept(chat.anchorX())));
        ChatActions.register(new BuiltIn(CLIPBOARD, ChatIcons.Icon.CLIPBOARD, "toolbar.clipboard", "toolbar.clipboard.tip",
                clipboardKey, () -> ChatActions.State.READY, chat -> chat.popups().toggleClipboard().accept(chat.anchorX())));
        ChatActions.register(new BuiltIn(COORDS, ChatIcons.Icon.COORDS, "toolbar.coords", null, coordsKey,
                () -> CoordinateShare.allowed(Minecraft.getInstance()) ? ChatActions.State.READY : ChatActions.State.UNAVAILABLE,
                chat -> {
                    String text = CoordinateShare.format(Minecraft.getInstance());
                    if (text != null) chat.insert(text);
                }));
        ChatActions.register(new BuiltIn(SETTINGS, ChatIcons.Icon.SETTINGS, "toolbar.settings", "toolbar.settings.tip", null,
                () -> ChatActions.State.READY, chat -> chat.popups().openSettings().run()));
    }

    /**
     * One of the built-in buttons. Each works on open chat only (popups open above their button);
     * from the game, their keys are read where Modern Chat registers them.
     */
    private record BuiltIn(String id, ChatIcons.Icon shape, String labelKey, @Nullable String tipKey,
                           @Nullable KeyMapping gameKey, Supplier<ChatActions.State> stateNow,
                           Consumer<InputBar.ChatHost> onChat) implements ChatActions.Action {
        @Override
        public Component label() {
            return Lang.c(labelKey);
        }

        @Override
        public Component tooltip() {
            if (id.equals(COORDS)) {
                return Lang.c(state() == ChatActions.State.READY ? "toolbar.coords.tip" : "toolbar.coords.hidden");
            }
            return tipKey == null ? label() : Lang.c(tipKey);
        }

        @Override
        public ChatActions.Icon icon() {
            return ChatIcons.shape(shape);
        }

        @Override
        public ChatActions.State state() {
            return stateNow.get();
        }

        @Override
        public void run(ChatActions.Host host) {
            if (host instanceof InputBar.ChatHost chat) onChat.accept(chat);
            else ModernChatClient.LOGGER.debug("{} runs in open chat only", id);
        }

        @Override
        public boolean inBarByDefault() {
            return true;
        }
    }
}
