package dev.rtmkrptn.modernchat.module.input;

import dev.rtmkrptn.modernchat.ModernChatClient;
import dev.rtmkrptn.modernchat.OutgoingMessage;
import dev.rtmkrptn.modernchat.api.ChatActions;
import net.minecraft.client.Minecraft;

/** Where an action runs when its key is pressed in the game, without open chat. */
final class GameHost implements ChatActions.Host {
    static final GameHost INSTANCE = new GameHost();

    private GameHost() {
    }

    @Override
    public String text() {
        return "";
    }

    @Override
    public void insert(String text) {
        ModernChatClient.reopenChat(Minecraft.getInstance(), text);
    }

    @Override
    public void setText(String text) {
        ModernChatClient.reopenChat(Minecraft.getInstance(), text);
    }

    /** Sends as open chat would: emoji codes expanded, kept in the chat's history, a command when it starts with "/". */
    @Override
    public void send(String text) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || text.isBlank()) return;
        dev.rtmkrptn.modernchat.compat.Mc.chat().addRecentChat(text);
        String message = OutgoingMessage.process(text);
        if (message.startsWith("/")) mc.player.connection.sendCommand(message.substring(1));
        else mc.player.connection.sendChat(message);
    }

    @Override
    public boolean chatOpen() {
        return false;
    }
}
