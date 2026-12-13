package dev.rtmkrptn.modernchat;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.arguments.StringArgumentType;
import dev.rtmkrptn.modernchat.clipboard.ClipboardHistory;
import dev.rtmkrptn.modernchat.config.ModernChatConfig;
import dev.rtmkrptn.modernchat.coords.CoordinateShare;
import dev.rtmkrptn.modernchat.emoji.EmojiRegistry;
import dev.rtmkrptn.modernchat.media.MediaRegistry;
import dev.rtmkrptn.modernchat.mixin.ChatComponentAccessor;
import dev.rtmkrptn.modernchat.screen.SettingsScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Locale;

public final class ModernChatClient implements ClientModInitializer {
    public static final String MOD_ID = "modernchat";
    public static final Logger LOGGER = LoggerFactory.getLogger("ModernChat");

    private static final KeyMapping.Category CATEGORY =
            KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"));

    private static KeyMapping clipboardKey;
    private static KeyMapping shareCoordsKey;
    private static KeyMapping copyCoordsKey;

    /** Screens requested by a command open on the next tick, after the chat screen has closed. */
    private static @Nullable Screen pendingScreen;

    @Override
    public void onInitializeClient() {
        ModernChatConfig.moveOldFiles();
        ModernChatConfig.load();
        EmojiRegistry.load();
        dev.rtmkrptn.modernchat.emoji.ColorEmoji.load();
        ClipboardHistory.load();

        clipboardKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.modernchat.clipboard_history", InputConstants.KEY_J, CATEGORY));
        shareCoordsKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.modernchat.share_coords", InputConstants.UNKNOWN.getValue(), CATEGORY));
        copyCoordsKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.modernchat.copy_coords", InputConstants.UNKNOWN.getValue(), CATEGORY));

        dev.rtmkrptn.modernchat.module.input.BuiltInActions.register(clipboardKey, shareCoordsKey);
        dev.rtmkrptn.modernchat.module.input.CustomActions.registerKeys(CATEGORY);
        dev.rtmkrptn.modernchat.module.input.CustomActions.sync();

        ClientTickEvents.END_CLIENT_TICK.register(ModernChatClient::onEndTick);
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.JOIN.register(
                (handler, sender, mc) -> {
                    dev.rtmkrptn.modernchat.chat.ChatMessages.newSession();
                    dev.rtmkrptn.modernchat.module.stage.MediaStage.clear();
                });
        ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> ClipboardHistory.save());
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, context) -> dispatcher.register(
                ClientCommands.literal("modernchat")
                        .then(ClientCommands.literal("coords").executes(c -> {
                            CoordinateShare.sendToChat(c.getSource().getClient());
                            return 1;
                        }))
                        .then(ClientCommands.literal("clipboard").executes(c -> {
                            openClipboardRequested = true;
                            pendingScreen = new ChatScreen("", false);
                            return 1;
                        }))
                        .then(ClientCommands.literal("emoji").executes(c -> {
                            Minecraft mc = c.getSource().getClient();
                            openEmojiRequested = true;
                            pendingScreen = new ChatScreen("", false);
                            return 1;
                        }))
                        .then(ClientCommands.literal("settings").executes(c -> {
                            Minecraft mc = c.getSource().getClient();
                            pendingScreen = new SettingsScreen(() -> dev.rtmkrptn.modernchat.compat.Mc.setScreen(null));
                            return 1;
                        }))
                        .then(ClientCommands.literal("media")
                                .then(ClientCommands.literal("clear").executes(c -> {
                                    MediaRegistry.clear();
                                    c.getSource().sendFeedback(Lang.c("command.unloaded"));
                                    return 1;
                                }))
                                .then(ClientCommands.literal("status").executes(c -> {
                                    c.getSource().sendFeedback(Lang.c("command.status",
                                            MediaRegistry.textureBytes() / (1024 * 1024) + " / "
                                            + ModernChatConfig.get().textureMemoryBudgetMb + " MB"));
                                    return 1;
                                })))
                        .then(ClientCommands.literal("reload").executes(c -> {
                            ModernChatConfig.load();
                            EmojiRegistry.load();
                            dev.rtmkrptn.modernchat.module.input.CustomActions.sync();
                            c.getSource().sendFeedback(Lang.c("command.reloaded"));
                            return 1;
                        }))));

        LOGGER.info("Modern Chat ready: {} emoji shortcodes, {} clipboard entries",
                EmojiRegistry.all().size(), ClipboardHistory.entries().size());
    }

    private static void onEndTick(Minecraft mc) {
        ClipboardHistory.tick(mc);

        if (pendingScreen != null) {
            dev.rtmkrptn.modernchat.compat.Mc.setScreen(pendingScreen);
            pendingScreen = null;
        }
        while (clipboardKey.consumeClick()) {
            if (dev.rtmkrptn.modernchat.compat.Mc.screen() == null) {
                openClipboardRequested = true;
                dev.rtmkrptn.modernchat.compat.Mc.setScreen(new ChatScreen("", false));
            }
        }
        while (shareCoordsKey.consumeClick()) {
            CoordinateShare.sendToChat(mc);
        }
        while (copyCoordsKey.consumeClick()) {
            CoordinateShare.copyToClipboard(mc);
        }
        dev.rtmkrptn.modernchat.module.input.CustomActions.tick(mc);
    }

    private static boolean openClipboardRequested;

    /** The keybind and command open chat with the clipboard popup showing. */
    public static boolean consumeOpenClipboardRequest() {
        boolean r = openClipboardRequested;
        openClipboardRequested = false;
        return r;
    }

    // ---- returning to chat from Modern Chat's screens -------------------------------------------

    /** Reopens chat with {@code value}, with the cursor at the end. */
    public static void reopenChat(Minecraft mc, String value) {
        dev.rtmkrptn.modernchat.compat.Mc.setScreen(new ChatScreen(value, false));
    }

    /** Reopens chat with {@code text} inserted at {@code cursor}. */
    public static void insertIntoChat(Minecraft mc, String value, int cursor, String text) {
        int at = Math.max(0, Math.min(cursor, value.length()));
        reopenChat(mc, value.substring(0, at) + text + value.substring(at));
    }


    private static boolean openEmojiRequested;

    /** Opens chat with the emoji picker showing. */
    public static void openChatWithEmoji(Minecraft mc) {
        openEmojiRequested = true;
        dev.rtmkrptn.modernchat.compat.Mc.setScreen(new ChatScreen("", false));
    }

    public static boolean consumeOpenEmojiRequest() {
        boolean r = openEmojiRequested;
        openEmojiRequested = false;
        return r;
    }

    // ---- helpers shared with the mixins ----------------------------------------------------

    public static void notify(Component message) {
        Minecraft mc = Minecraft.getInstance();
        dev.rtmkrptn.modernchat.compat.Mc.chat().addClientSystemMessage(
                Component.literal("[Modern Chat] ").withStyle(ChatFormatting.DARK_AQUA).append(message));
    }

    /** Rebuilds chat lines (so spacers appear or disappear) without resetting the scroll position. */
    /**
     * Rebuilds the chat's lines (a picture changed size, a message was hidden). Never while the
     * chat draws: it walks its lines by position, and a rebuild would pull them from under it. A
     * rebuild asked for then (media loading again as it comes back on screen) waits until the
     * chat has finished drawing.
     */
    public static void refreshChatLayout() {
        if (dev.rtmkrptn.modernchat.render.ChatRenderState.drawing()) {
            dev.rtmkrptn.modernchat.render.ChatRenderState.rebuildAfterDrawing();
            return;
        }
        ((ChatComponentAccessor) dev.rtmkrptn.modernchat.compat.Mc.chat()).modernchat$refreshTrimmedMessages();
    }

    /** Height of one chat line, as {@code ChatComponent.extractRenderState} computes it. */
    public static int chatEntryHeight(Minecraft mc) {
        double spacing = dev.rtmkrptn.modernchat.design.theme.Themes.lineSpacing();
        return (int) (9 * (spacing + 1.0));
    }

    /** Distance from a line's bottom edge to where its text is drawn, as vanilla computes it. */
    public static int chatEntryBottomToMessageY(Minecraft mc) {
        double spacing = dev.rtmkrptn.modernchat.design.theme.Themes.lineSpacing();
        return (int) Math.round(8.0 * (spacing + 1.0) - 4.0 * spacing);
    }
}
