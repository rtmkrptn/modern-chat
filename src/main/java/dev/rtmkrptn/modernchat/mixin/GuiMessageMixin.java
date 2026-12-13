package dev.rtmkrptn.modernchat.mixin;

import dev.rtmkrptn.modernchat.design.Design;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.rtmkrptn.modernchat.chat.ChatMessages;
import dev.rtmkrptn.modernchat.media.MediaLinks;
import dev.rtmkrptn.modernchat.render.MediaSpacer;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.List;

/**
 * Line layout: drops the repeated name from stacked messages, cuts out link text a picture
 * replaces, appends spacer lines that make room for pictures, and notes each message width for
 * its card.
 */
@Mixin(GuiMessage.class)
public abstract class GuiMessageMixin {
    @Shadow
    public abstract Component content();

    /**
     * The text to lay out: a stacked message without its repeated name, and without links that a
     * picture now stands in for.
     */
    @ModifyArg(method = "splitLines",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/components/ComponentRenderUtils;wrapComponents(Lnet/minecraft/network/chat/FormattedText;ILnet/minecraft/client/gui/Font;)Ljava/util/List;"),
            index = 0)
    private FormattedText modernchat$textForLayout(FormattedText text) {
        if (!(text instanceof Component component)) return text;
        Component laid = MediaLinks.withoutReplacedLinks(dev.rtmkrptn.modernchat.module.feed.Feed.forLayout(component), MediaLinks.refsIn(component));
        return dev.rtmkrptn.modernchat.emoji.ColorEmoji.apply(laid);
    }

    /** Wrap so the message's card, from its text start to its right padding, stays inside the chat. */
    @ModifyArg(method = "splitLines",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/components/ComponentRenderUtils;wrapComponents(Lnet/minecraft/network/chat/FormattedText;ILnet/minecraft/client/gui/Font;)Ljava/util/List;"),
            index = 1)
    private int modernchat$wrapWidth(int width) {
        return Math.max(20, width - dev.rtmkrptn.modernchat.module.feed.Feed.wrapInset(content()));
    }

    @ModifyReturnValue(method = "splitLines", at = @At("RETURN"))
    private List<FormattedCharSequence> modernchat$layout(List<FormattedCharSequence> lines, Font font, int maxWidth) {
        List<FormattedCharSequence> out = lines;
        // Lines are moved to their text start when drawn, so pictures sit at x=0 too.
        out = MediaLinks.withSpacers(content(), out, maxWidth - dev.rtmkrptn.modernchat.module.feed.Feed.wrapInset(content()), 0);

        int max = 0;
        int firstWidth = 0;
        int lastWidth = 0;
        for (int i = 0; i < out.size(); i++) {
            FormattedCharSequence line = out.get(i);
            // Continuation lines are drawn their wrap indent further left (ChatMessages.lineX).
            int w = line instanceof MediaSpacer s ? s.x() + s.drawWidth()
                    : font.width(line) - (i > 0 && Design.current().restyles() ? ChatMessages.leadingSpace(line) : 0);
            if (i == 0) firstWidth = w;
            lastWidth = w;
            max = Math.max(max, w);
        }
        if (out.isEmpty() || !Design.current().restyles()) return out;
        // The time sits after the last line, inside the bubble; when the line is too long for
        // that, it gets a row of its own, as in Telegram.
        boolean lastIsCard = out.getLast() instanceof MediaSpacer s && s.card();
        boolean lastIsPicture = out.getLast() instanceof MediaSpacer && !lastIsCard;
        int time = dev.rtmkrptn.modernchat.module.feed.Feed.timeWidth(content());
        int wrap = maxWidth - dev.rtmkrptn.modernchat.module.feed.Feed.wrapInset(content());
        // Under a link preview card the time gets its own row, so it never covers the card.
        boolean timeRow = time > 0 && !lastIsPicture
                && (lastIsCard || lastWidth + dev.rtmkrptn.modernchat.module.feed.Feed.timeGap() + time > Math.max(wrap, max));
        if (timeRow) {
            out = new java.util.ArrayList<>(out);
            out.add(FormattedCharSequence.EMPTY);
        }
        ChatMessages.rememberLayout((GuiMessage) (Object) this, out.get(0), firstWidth, max, lastWidth, lastIsPicture, timeRow);
        return out;
    }
}
