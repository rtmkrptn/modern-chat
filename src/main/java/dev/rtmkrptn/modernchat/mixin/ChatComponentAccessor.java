package dev.rtmkrptn.modernchat.mixin;

import net.minecraft.client.gui.components.ChatComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ChatComponent.class)
public interface ChatComponentAccessor {
    /** Re-splits all messages into lines; unlike {@code rescaleChat()} it keeps the scroll position. */
    @Invoker("refreshTrimmedMessages")
    void modernchat$refreshTrimmedMessages();

    /** Every chat line, newest first. */
    @Accessor("trimmedMessages")
    java.util.List<net.minecraft.client.multiplayer.chat.GuiMessage.Line> modernchat$trimmedMessages();

    /** Every message, newest first. */
    @Accessor("allMessages")
    java.util.List<net.minecraft.client.multiplayer.chat.GuiMessage> modernchat$allMessages();
}
