package dev.rtmkrptn.modernchat.mixin;

import dev.rtmkrptn.modernchat.clipboard.ClipboardHistory;
import net.minecraft.client.KeyboardHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Records copies made inside the game (chat, F3+C, mods) in the clipboard history, and lets the
 * input bar's shortcuts see a key first, before chat, its text box and the game's key mappings
 * (see Shortcuts).
 */
@Mixin(KeyboardHandler.class)
public abstract class KeyboardHandlerMixin {
    @Inject(method = "keyPress", at = @At("HEAD"), cancellable = true)
    private void modernchat$shortcut(long window, int action, net.minecraft.client.input.KeyEvent event, CallbackInfo ci) {
        if (dev.rtmkrptn.modernchat.module.input.Shortcuts.onKey(action, event)) ci.cancel();
    }

    @Inject(method = "charTyped", at = @At("HEAD"), cancellable = true)
    private void modernchat$shortcutChar(long window, net.minecraft.client.input.CharacterEvent event, CallbackInfo ci) {
        if (dev.rtmkrptn.modernchat.module.input.Shortcuts.onChar()) ci.cancel();
    }

    @Inject(method = "setClipboard", at = @At("TAIL"))
    private void modernchat$record(String text, CallbackInfo ci) {
        ClipboardHistory.onSetClipboard(text);
    }
}
