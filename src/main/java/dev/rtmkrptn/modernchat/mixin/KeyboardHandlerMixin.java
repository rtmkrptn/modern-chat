package dev.rtmkrptn.modernchat.mixin;

import dev.rtmkrptn.modernchat.clipboard.ClipboardHistory;
import net.minecraft.client.KeyboardHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Records copies made inside the game (chat, F3+C, mods) in the clipboard history. */
@Mixin(KeyboardHandler.class)
public abstract class KeyboardHandlerMixin {
    @Inject(method = "setClipboard", at = @At("TAIL"))
    private void modernchat$record(String text, CallbackInfo ci) {
        ClipboardHistory.onSetClipboard(text);
    }
}
