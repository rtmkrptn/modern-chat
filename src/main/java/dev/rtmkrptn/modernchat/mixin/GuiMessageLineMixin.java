package dev.rtmkrptn.modernchat.mixin;


import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.rtmkrptn.modernchat.chat.ChatMessages;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The old line-by-line renderer fades lines by vanilla's clock: line ages are shifted so they go
 * when {@link dev.rtmkrptn.modernchat.chat.MessageLife} says. Laid out by message (ChatView), vanilla's
 * clock is left alone: the mod decides from the message's real arrival.
 */
@Mixin(GuiMessage.Line.class)
public abstract class GuiMessageLineMixin {
    @Shadow
    public abstract GuiMessage parent();

    @ModifyReturnValue(method = "addedTime", at = @At("RETURN"))
    private int modernchat$groupFade(int own) {
        if (dev.rtmkrptn.modernchat.chat.view.ChatView.active()) return own;
        return dev.rtmkrptn.modernchat.chat.MessageLife.vanillaFadeFrom(parent(), own);
    }
}
