package dev.rtmkrptn.modernchat.mixin;

import dev.rtmkrptn.modernchat.design.Design;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.rtmkrptn.modernchat.chat.ChatLayoutState;
import dev.rtmkrptn.modernchat.chat.ChatMessages;
import dev.rtmkrptn.modernchat.render.ChatMediaRenderer;
import dev.rtmkrptn.modernchat.render.MediaSpacer;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.multiplayer.chat.GuiMessageTag;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The per-line hook. In 26.3 the chat lines are not drawn by the private
 * {@code ChatComponent.extractRenderState(ChatGraphicsAccess, ...)} itself but by an anonymous
 * {@code LineConsumer} it creates ({@code ChatComponent$1}), whose {@code accept(Line, int, float)}
 * calls {@code ChatGraphicsAccess.handleMessage(y, alpha, content)} once per visible line.
 * Wrapping that call gives vanilla's exact line position and fade.
 */
@Mixin(targets = "net.minecraft.client.gui.components.ChatComponent$1")
public abstract class ChatLineConsumerMixin {
    @Unique
    private boolean modernchat$moved;
    @Unique
    private float modernchat$drop;
    @Unique
    private boolean modernchat$clipped;

    /** A line coming back as chat opens fades in with its place (see FadeCollapse). */
    @org.spongepowered.asm.mixin.injection.ModifyVariable(method = "accept", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private float modernchat$fadeWithPlace(float alpha, GuiMessage.Line line) {
        return ChatLayoutState.access() == null || dev.rtmkrptn.modernchat.chat.view.ChatView.driving() ? alpha : dev.rtmkrptn.modernchat.chat.FadeCollapse.alpha(line, alpha);
    }

    /** Moves the line into its place (see ChatLayoutState), or skips it if that is past the top. */
    @Inject(method = "accept", at = @At("HEAD"), cancellable = true)
    private void modernchat$place(GuiMessage.Line line, int index, float alpha, CallbackInfo ci) {
        modernchat$moved = false;
        modernchat$drop = 0;
        modernchat$clipped = false;
        ChatComponent.ChatGraphicsAccess access = ChatLayoutState.access();
        if (access == null || dev.rtmkrptn.modernchat.chat.view.ChatView.driving()) return;
        // A message whose place is part collapsed is cut where the messages above it reach.
        modernchat$clipped = dev.rtmkrptn.modernchat.chat.FadeCollapse.pushClip(dev.rtmkrptn.modernchat.render.ChatRenderState.graphics(), index);
        // Messages below that faded out give up their place smoothly: this line glides down.
        float drop = dev.rtmkrptn.modernchat.chat.FadeCollapse.drop(ChatLayoutState.passScroll(), index);
        if (drop != 0) {
            access.updatePose(m -> m.translate(0, drop));
            modernchat$drop = drop;
        }
        if (!Design.current().restyles()) return;
        if (!ChatLayoutState.textFits(index)) {
            modernchat$undoDrop(access);
            modernchat$unclip();
            ci.cancel();
            return;
        }
        modernchat$moved = ChatLayoutState.push(access, index, line);
    }

    @Inject(method = "accept", at = @At("RETURN"))
    private void modernchat$unplace(GuiMessage.Line line, int index, float alpha, CallbackInfo ci) {
        ChatComponent.ChatGraphicsAccess access = ChatLayoutState.access();
        if (modernchat$moved && access != null) ChatLayoutState.pop(access, index, line);
        modernchat$moved = false;
        if (access != null) modernchat$undoDrop(access);
        modernchat$unclip();
    }

    @Unique
    private void modernchat$unclip() {
        if (modernchat$clipped) dev.rtmkrptn.modernchat.chat.FadeCollapse.popClip(dev.rtmkrptn.modernchat.render.ChatRenderState.graphics());
        modernchat$clipped = false;
    }

    @Unique
    private void modernchat$undoDrop(ChatComponent.ChatGraphicsAccess access) {
        float drop = modernchat$drop;
        if (drop != 0) access.updatePose(m -> m.translate(0, -drop));
        modernchat$drop = 0;
    }

    /**
     * Vanilla's message-tag stripe (system, modified or unsigned messages): left out in the
     * bubble look, kept as it is in vanilla's.
     */
    @WrapOperation(method = "accept",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;handleTag(IIIIFLnet/minecraft/client/multiplayer/chat/GuiMessageTag;)V"))
    private void modernchat$tagOnCardEdge(ChatComponent.ChatGraphicsAccess access, int x0, int y0, int x1, int y1,
                                       float alpha, GuiMessageTag tag, Operation<Void> original,
                                       @Local(argsOnly = true) GuiMessage.Line line) {
        if (!Design.current().restyles()) {
            original.call(access, x0, y0, x1, y1, alpha, tag);
            return;
        }
        // Bubbles carry no stripe, as in Telegram.
    }

    @WrapOperation(method = "accept",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;handleMessage(IFLnet/minecraft/util/FormattedCharSequence;)Z"))
    private boolean modernchat$drawMedia(ChatComponent.ChatGraphicsAccess access, int y, float alpha,
                                      FormattedCharSequence content, Operation<Boolean> original,
                                      @Local(argsOnly = true) GuiMessage.Line line) {
        net.minecraft.client.gui.GuiGraphicsExtractor g = dev.rtmkrptn.modernchat.render.ChatRenderState.graphics();
        if (g != null) {
            // Where this line went, for mouse selection; and the selection's blue behind the text.
            dev.rtmkrptn.modernchat.chat.ChatSelection.record(g, line, y);
            float[] h = dev.rtmkrptn.modernchat.chat.ChatSelection.highlight(line);
            if (h != null) {
                access.fill((int) Math.floor(h[0]), y - 1, (int) Math.ceil(h[1]), y + 8,
                        dev.rtmkrptn.modernchat.chat.ChatSelection.highlightColor());
            }
        }
        boolean hovered = original.call(access, y, alpha, content);
        if (content instanceof MediaSpacer spacer) {
            if (spacer.ref().external()) spacer.ref().noteMessage(line.parent());
            if (!dev.rtmkrptn.modernchat.chat.view.ChatView.driving()) {
                ChatMediaRenderer.drawBand(spacer, y, alpha, line.parent().content());
            } else if (spacer.band() == 0) {
                // Laid out by message: the picture is drawn whole from its top line (see ChatView).
                ChatMediaRenderer.drawWhole(spacer, y, alpha, line.parent().content());
            }
        }
        if (Design.current().restyles()) dev.rtmkrptn.modernchat.module.feed.Feed.drawLineExtras(line, y, alpha);
        return hovered;
    }
}
