package dev.rtmkrptn.modernchat.design.component;

import dev.rtmkrptn.modernchat.element.Sender;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.util.ARGB;

/** Master component: the sender's head, or a square of their colour when the game doesn't know them. */
public final class Head {
    private Head() {
    }

    public static void draw(GuiGraphicsExtractor g, Sender sender, int x, int y, int size, float alpha) {
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        PlayerInfo info = connection == null || sender.id() == null ? null : connection.getPlayerInfo(sender.id());
        // Known only by name (a server's chat format): the tab list may still have them.
        if (info == null && connection != null && sender.name() != null) info = connection.getPlayerInfoIgnoreCase(sender.name());
        if (info != null) {
            PlayerFaceExtractor.extractRenderState(g, info.getSkin(), x, y, size, ARGB.white(alpha));
        } else {
            g.fill(x, y, x + size, y + size, ARGB.color(Opacity.toByte(alpha), sender.accent()));
        }
    }
}
