package dev.rtmkrptn.modernchat.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.rtmkrptn.modernchat.emoji.ColorEmoji;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * In the chat box an emoji sequence (👨‍🦲, families, flags) is drawn as one glyph. The cursor
 * steps over it as a whole, and the box measures text the way it draws it, so the cursor,
 * selection, clicks and scrolling line up without padding.
 */
@Mixin(EditBox.class)
public abstract class EditBoxMixin {
    @Shadow
    private String value;

    @Shadow
    private int cursorPos;

    private boolean modernchat$active() {
        return ColorEmoji.inputActive(this, value);
    }

    @ModifyReturnValue(method = "getCursorPos(I)I", at = @At("RETURN"))
    private int modernchat$stepOverEmoji(int pos, int delta) {
        return modernchat$active() ? ColorEmoji.snap(value, pos, Integer.signum(pos - cursorPos)) : pos;
    }

    @ModifyVariable(method = "setCursorPosition", at = @At("HEAD"), argsOnly = true)
    private int modernchat$notInsideEmoji(int pos) {
        return modernchat$active() ? ColorEmoji.snap(value, pos, 0) : pos;
    }

    @Redirect(method = {"extractWidgetRenderState", "updateTextPosition", "getScreenX"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Font;width(Ljava/lang/String;)I"))
    private int modernchat$width(Font font, String text) {
        return modernchat$active() ? ColorEmoji.inputWidth(text, font) : font.width(text);
    }

    @Redirect(method = {"extractWidgetRenderState", "updateTextPosition", "scrollTo", "findClickedPositionInText"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Font;plainSubstrByWidth(Ljava/lang/String;I)Ljava/lang/String;"))
    private String modernchat$fit(Font font, String text, int width) {
        return modernchat$active() ? ColorEmoji.inputFit(text, width, false, font) : font.plainSubstrByWidth(text, width);
    }

    @Redirect(method = "scrollTo",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Font;plainSubstrByWidth(Ljava/lang/String;IZ)Ljava/lang/String;"))
    private String modernchat$fitTail(Font font, String text, int width, boolean tail) {
        return modernchat$active() ? ColorEmoji.inputFit(text, width, tail, font) : font.plainSubstrByWidth(text, width, tail);
    }
}
