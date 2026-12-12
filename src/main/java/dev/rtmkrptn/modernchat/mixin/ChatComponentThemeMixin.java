package dev.rtmkrptn.modernchat.mixin;

import dev.rtmkrptn.modernchat.design.theme.Themes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.ChatComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * The chat's look comes from the current style's theme, not vanilla's Chat Settings: wherever
 * vanilla's chat reads text size, width, heights, line spacing or opacity, it gets the theme's.
 * Only the chat reads them this way; options.txt and everything else keep vanilla's values.
 */
@Mixin(ChatComponent.class)
public abstract class ChatComponentThemeMixin {
    @Redirect(method = "*",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/OptionInstance;get()Ljava/lang/Object;"))
    private Object modernchat$themed(OptionInstance<?> option) {
        Object themed = themed(option);
        return themed != null ? themed : option.get();
    }

    private static Object themed(OptionInstance<?> option) {
        Options o = Minecraft.getInstance().options;
        if (option == o.chatScale()) return Themes.chatScale();
        if (option == o.chatWidth()) return Themes.chatWidthValue();
        if (option == o.chatHeightFocused()) return Themes.heightOpenValue();
        if (option == o.chatHeightUnfocused()) return Themes.heightClosedValue();
        if (option == o.chatLineSpacing()) return Themes.lineSpacing();
        if (option == o.chatOpacity()) return Themes.chatOpacityValue();
        if (option == o.textBackgroundOpacity()) return Themes.backgroundOpacity();
        return null;
    }
}
