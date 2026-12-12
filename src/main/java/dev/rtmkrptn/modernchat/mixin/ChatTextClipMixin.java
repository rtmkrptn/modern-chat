package dev.rtmkrptn.modernchat.mixin;

import dev.rtmkrptn.modernchat.chat.ChatLayoutState;
import net.minecraft.client.gui.ActiveTextCollector;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Chat text takes its clip rectangle from parameters made when the pass starts, before the
 * smooth-scroll clip exists, so without this the letters of a line sliding past the top or
 * bottom edge would be drawn outside it while its card is cut.
 */
@Mixin(targets = {
        "net.minecraft.client.gui.components.ChatComponent$DrawingFocusedGraphicsAccess",
        "net.minecraft.client.gui.components.ChatComponent$DrawingBackgroundGraphicsAccess"
}, remap = false)
public abstract class ChatTextClipMixin {
    @Shadow(remap = false)
    private ActiveTextCollector.Parameters parameters;

    /** The clip the parameters came with, so a line's own cut does not stay for the lines after it. */
    @org.spongepowered.asm.mixin.Unique
    private net.minecraft.client.gui.navigation.ScreenRectangle modernchat$baseScissor;
    @org.spongepowered.asm.mixin.Unique
    private boolean modernchat$captured;

    @Inject(method = "handleMessage", at = @At("HEAD"), remap = false)
    private void modernchat$clipText(int y, float alpha, FormattedCharSequence content, CallbackInfoReturnable<Boolean> cir) {
        if (!modernchat$captured) {
            modernchat$baseScissor = parameters.scissor();
            modernchat$captured = true;
        }
        var clip = ChatLayoutState.textClip();
        // Only the clip changes: the parameters also carry the line's pose (updatePose).
        parameters = new ActiveTextCollector.Parameters(parameters.pose(), parameters.opacity(),
                clip != null ? clip : modernchat$baseScissor);
    }
}
