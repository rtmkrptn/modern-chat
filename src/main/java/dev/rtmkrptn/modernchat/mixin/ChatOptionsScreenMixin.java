package dev.rtmkrptn.modernchat.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.rtmkrptn.modernchat.Lang;
import dev.rtmkrptn.modernchat.screen.ThemeScreen;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.ChatOptionsScreen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Arrays;

/**
 * Vanilla's Chat Settings without the options Modern Chat's themes replace (text size, width,
 * heights, line spacing, opacities): those no longer change the chat, so they are not offered.
 * In their place, a button to Modern Chat's Appearance screen.
 */
@Mixin(ChatOptionsScreen.class)
public abstract class ChatOptionsScreenMixin extends OptionsSubScreen {
    private ChatOptionsScreenMixin(Screen lastScreen, Options options, Component title) {
        super(lastScreen, options, title);
    }

    @ModifyReturnValue(method = "options", at = @At("RETURN"))
    private static OptionInstance<?>[] modernchat$withoutVisuals(OptionInstance<?>[] all, Options o) {
        return Arrays.stream(all)
                .filter(option -> option != o.chatScale() && option != o.chatWidth()
                        && option != o.chatHeightFocused() && option != o.chatHeightUnfocused()
                        && option != o.chatLineSpacing() && option != o.chatOpacity()
                        && option != o.textBackgroundOpacity())
                .toArray(OptionInstance<?>[]::new);
    }

    @Inject(method = "addOptions", at = @At("TAIL"))
    private void modernchat$appearanceButton(CallbackInfo ci) {
        Screen self = this;
        dev.rtmkrptn.modernchat.compat.Mc.addWide(list, Button.builder(Lang.c("theme.open"), b -> dev.rtmkrptn.modernchat.compat.Mc.setScreen(new ThemeScreen(self)))
                .width(310)
                .tooltip(Tooltip.create(Lang.c("theme.open.tip")))
                .build());
    }
}
