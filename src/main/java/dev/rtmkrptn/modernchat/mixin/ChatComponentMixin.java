package dev.rtmkrptn.modernchat.mixin;

import dev.rtmkrptn.modernchat.design.Design;
import dev.rtmkrptn.modernchat.design.Space;

import dev.rtmkrptn.modernchat.ModernChatClient;
import dev.rtmkrptn.modernchat.chat.ChatLayoutState;
import dev.rtmkrptn.modernchat.chat.ChatMessages;
import dev.rtmkrptn.modernchat.chat.SmoothScroll;
import dev.rtmkrptn.modernchat.chat.view.ChatView;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.Minecraft;
import dev.rtmkrptn.modernchat.media.MediaLinks;
import dev.rtmkrptn.modernchat.render.ChatRenderState;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.multiplayer.chat.GuiMessageSource;
import net.minecraft.client.multiplayer.chat.GuiMessageTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MessageSignature;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(ChatComponent.class)
public abstract class ChatComponentMixin {
    @Shadow
    @Final
    private List<GuiMessage.Line> trimmedMessages;
    @Shadow
    private int chatScrollbarPos;
    @Shadow
    private boolean newMessageSinceScroll;

    @Shadow
    public abstract int getLinesPerPage();

    @Shadow
    private double getScale() {
        throw new AssertionError();
    }

    @Shadow
    public abstract boolean isChatFocused();

    /**
     * Open chat reaches down to the input bar, so messages scroll out of view at the bar as they
     * do at the top of the screen, instead of at vanilla's line 40px above the bottom. It slides
     * there when chat opens and back when it closes. Applied to the screen height vanilla is
     * given, so drawing and its mouse lookup move together.
     */
    @ModifyVariable(method = "extractRenderState(Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;IILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;)V",
            at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private int modernchat$downToInputBar(int height) {
        return height + Math.round(modernchat$openShift());
    }

    /** Open chat slides down toward the input bar as far and as fast as the design system says. */
    @Unique
    private static final dev.rtmkrptn.modernchat.design.motion.Anim modernchat$shift = new dev.rtmkrptn.modernchat.design.motion.Anim(0);
    @Unique
    private static long modernchat$shiftNanos;

    @Unique
    private float modernchat$openShift() {
        dev.rtmkrptn.modernchat.design.motion.MotionNow motion = Design.current().motion();
        float target = isChatFocused() ? motion.openShift() : -dev.rtmkrptn.modernchat.api.ChatHud.reserved();
        long now = System.nanoTime();
        float dt = dev.rtmkrptn.modernchat.design.motion.Motion.since(modernchat$shiftNanos, now);
        modernchat$shiftNanos = now;
        modernchat$shift.target(target);
        modernchat$shift.step(dt, motion.open());
        float shift = modernchat$shift.value();
        // Vanilla moves the chat by whole GUI pixels; the rest is added to every message's place.
        ChatView.openFraction(shift - Math.round(shift));
        return shift;
    }

    /** Works out where each visible line goes for this pass (drawing or vanilla's mouse lookup). */
    @Inject(method = "extractRenderState(Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;IILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;)V",
            at = @At("HEAD"))
    private void modernchat$beginLayout(ChatComponent.ChatGraphicsAccess access, int height, int ticks,
                                     ChatComponent.DisplayMode mode, CallbackInfo ci) {
        int lineHeight = ModernChatClient.chatEntryHeight(Minecraft.getInstance());
        int closedHeight = modernchat$closedHeight(ticks);
        boolean byMessage = ChatView.active();
        modernchat$shown = byMessage ? null : dev.rtmkrptn.modernchat.chat.FadeCollapse.prepare(trimmedMessages, ticks,
                isChatFocused(), lineHeight, closedHeight / lineHeight);
        // Same chat bottom vanilla works out for this pass.
        int bottom = net.minecraft.util.Mth.floor((height - 40) / (float) getScale());
        ChatLayoutState.scale((float) getScale());
        ChatLayoutState.begin(access, modernchat$lines(), chatScrollbarPos, getLinesPerPage(), lineHeight, bottom);
        if (byMessage) {
            ChatView.layout(trimmedMessages, ticks, isChatFocused(), lineHeight, bottom, closedHeight,
                    ChatLayoutState.scrolledPx());
        }
    }

    /**
     * Both of vanilla's line loops (backgrounds, then text and the mouse lookup) are driven by the
     * message layout: each line goes to vanilla's own drawing, already moved into its place.
     */
    @WrapOperation(method = "extractRenderState(Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;IILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/ChatComponent;forEachLine(Lnet/minecraft/client/gui/components/ChatComponent$AlphaCalculator;Lnet/minecraft/client/gui/components/ChatComponent$LineConsumer;)I",
                    ordinal = 0))
    private int modernchat$backgroundsByMessage(ChatComponent self, ChatComponent.AlphaCalculator alpha, ChatComponent.LineConsumer consumer,
                                             Operation<Integer> original,
                                             @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) ChatComponent.ChatGraphicsAccess access) {
        if (!ChatView.active()) return original.call(self, alpha, consumer);
        return ChatView.forEach(access, consumer, true);
    }

    @WrapOperation(method = "extractRenderState(Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;IILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/ChatComponent;forEachLine(Lnet/minecraft/client/gui/components/ChatComponent$AlphaCalculator;Lnet/minecraft/client/gui/components/ChatComponent$LineConsumer;)I",
                    ordinal = 1))
    private int modernchat$textByMessage(ChatComponent self, ChatComponent.AlphaCalculator alpha, ChatComponent.LineConsumer consumer,
                                      Operation<Integer> original,
                                      @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) ChatComponent.ChatGraphicsAccess access) {
        if (!ChatView.active()) return original.call(self, alpha, consumer);
        return ChatView.forEach(access, consumer, false);
    }

    @Inject(method = "extractRenderState(Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;IILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;)V",
            at = @At("RETURN"))
    private void modernchat$endLayout(ChatComponent.ChatGraphicsAccess access, int height, int ticks,
                                   ChatComponent.DisplayMode mode, CallbackInfo ci) {
        modernchat$shown = null;
        ChatLayoutState.end();
    }

    /**
     * During a drawing pass: the lines laid out, without messages that have faded out and given
     * up their place (see FadeCollapse). Vanilla places each line by its index among all lines,
     * faded ones included; that is fine while newer messages always fade after older ones, but a
     * kept message (see MessageLife) can outlast newer ones, and would then float above
     * the gap they left.
     */
    @Unique
    private @org.jspecify.annotations.Nullable List<GuiMessage.Line> modernchat$shown;

    /** The lines this pass lays out: all of them, or in closed chat those still showing. */
    @Unique
    private List<GuiMessage.Line> modernchat$lines() {
        return modernchat$shown != null ? modernchat$shown : trimmedMessages;
    }

    /** A line that was on screen when chat closed fades out instead of vanishing (see FadeCollapse). */
    @com.llamalad7.mixinextras.injector.ModifyExpressionValue(method = "forEachLine", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/components/ChatComponent$AlphaCalculator;calculate(Lnet/minecraft/client/multiplayer/chat/GuiMessage$Line;)F"))
    private float modernchat$fadeOnClose(float alpha, @com.llamalad7.mixinextras.sugar.Local GuiMessage.Line line) {
        return modernchat$shown == null ? alpha : dev.rtmkrptn.modernchat.chat.FadeCollapse.closedAlpha(line, alpha);
    }

    @Redirect(method = "forEachLine", at = @At(value = "FIELD",
            target = "Lnet/minecraft/client/gui/components/ChatComponent;trimmedMessages:Ljava/util/List;", opcode = org.objectweb.asm.Opcodes.GETFIELD))
    private List<GuiMessage.Line> modernchat$onlyShownLines(ChatComponent self) {
        return modernchat$lines();
    }

    /**
     * Open chat runs up to the top of the screen, like a messenger: older messages slide out of
     * view at the top edge instead of stopping at vanilla's chat height. Closed chat keeps it.
     */
    @ModifyReturnValue(method = "getHeight()I", at = @At("RETURN"))
    private int modernchat$fullHeightWhenOpen(int height) {
        if (!Design.current().restyles()) return height;
        int screen = Minecraft.getInstance().getWindow().getGuiScaledHeight();
        int full = net.minecraft.util.Mth.floor((screen - 40 + Math.round(modernchat$shift.value())) / getScale());
        if (isChatFocused()) return Math.max(height, full);
        return Math.min(full, Math.max(height, modernchat$heightForWholeMessage(height, modernchat$lines())));
    }

    /** The closed chat's height (see getHeight), worked out at any time: for the lines it will show. */
    @Unique
    private int modernchat$closedHeight(int ticks) {
        int height = ChatComponent.getHeight(dev.rtmkrptn.modernchat.design.theme.Themes.heightClosedValue());
        if (!Design.current().restyles()) return height;
        List<GuiMessage.Line> closed = new java.util.ArrayList<>(trimmedMessages.size());
        for (GuiMessage.Line line : trimmedMessages) {
            boolean inClosed = ChatView.active() ? dev.rtmkrptn.modernchat.chat.MessageLife.inClosedChat(line.parent())
                    : ticks - line.addedTime() < dev.rtmkrptn.modernchat.chat.FadeCollapse.GONE_AFTER;
            if (inClosed) closed.add(line);
        }
        int screen = Minecraft.getInstance().getWindow().getGuiScaledHeight();
        int full = net.minecraft.util.Mth.floor((screen - 40) / getScale());
        return Math.min(full, Math.max(height, modernchat$heightForWholeMessage(height, closed)));
    }

    /**
     * Closed chat: if the newest lines end partway through a message (a tall picture, a long
     * message), the height that shows that message whole. Lines are newest first; a line flagged
     * endOfEntry is the bottom line of its message.
     */
    @Unique
    private int modernchat$heightForWholeMessage(int height, List<GuiMessage.Line> lines) {
        int lh = ModernChatClient.chatEntryHeight(Minecraft.getInstance());
        int offset = Design.current().bottomReserve();
        int lastFit = -1;
        int i = 0;
        for (; i < lines.size(); i++) {
            if (i > 0) offset += dev.rtmkrptn.modernchat.module.feed.Feed.gapBetween(lines.get(i - 1), lines.get(i));
            if ((i + 1) * lh + offset + Design.current().topReserve() > height) break;
            lastFit = i;
        }
        if (i >= lines.size() || lastFit < 0 || lines.get(i).endOfEntry()) return height; // cut between messages
        // Carry on up to the top line of the message that was cut.
        int need;
        do {
            need = (i + 1) * lh + offset + Design.current().topReserve();
            i++;
            if (i < lines.size()) offset += dev.rtmkrptn.modernchat.module.feed.Feed.gapBetween(lines.get(i - 1), lines.get(i));
        } while (i < lines.size() && !lines.get(i).endOfEntry());
        return (need + lh - 1) / lh * lh;
    }

    /** While smooth scrolling, one more line than a page is visited: the one sliding in at the top. */
    @ModifyReturnValue(method = "getLinesPerPage", at = @At("RETURN"))
    private int modernchat$extraLineWhileSmooth(int lines) {
        if (!ChatLayoutState.inPass() || ChatView.active()) return lines;
        // Closed chat: also the lines above its area that are still fading out (see FadeCollapse).
        if (!isChatFocused()) return dev.rtmkrptn.modernchat.chat.FadeCollapse.visitLines(lines);
        return SmoothScroll.enabled() ? lines + 1 : lines;
    }

    /** Lines sliding past the top or bottom edge are cut there, like a messenger's list. */
    @Inject(method = "extractRenderState(Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;IILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/ChatComponent;forEachLine(Lnet/minecraft/client/gui/components/ChatComponent$AlphaCalculator;Lnet/minecraft/client/gui/components/ChatComponent$LineConsumer;)I"))
    private void modernchat$clipStart(ChatComponent.ChatGraphicsAccess access, int height, int ticks,
                                   ChatComponent.DisplayMode mode, CallbackInfo ci) {
        GuiGraphicsExtractor g = ChatRenderState.graphics();
        if (g != null && (SmoothScroll.enabled() || ChatView.active()) && isChatFocused()) {
            int bottom = ChatLayoutState.chatBottom();
            int top = bottom - ChatLayoutState.limit() - Design.current().topReserve();
            g.enableScissor(-64, top, 4096, bottom);
            // Same rectangle in screen space, for the text (see ChatTextClipMixin).
            var screen = new net.minecraft.client.gui.navigation.ScreenRectangle(0, 0, g.guiWidth(), g.guiHeight());
            var clip = new net.minecraft.client.gui.navigation.ScreenRectangle(-64, top, 4096 + 64, bottom - top)
                    .transformAxisAligned(g.pose()).intersection(screen);
            ChatLayoutState.setClipRect(clip != null ? clip : new net.minecraft.client.gui.navigation.ScreenRectangle(0, 0, 0, 0));
        }
    }

    @Inject(method = "extractRenderState(Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;IILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/ChatComponent;forEachLine(Lnet/minecraft/client/gui/components/ChatComponent$AlphaCalculator;Lnet/minecraft/client/gui/components/ChatComponent$LineConsumer;)I",
                    shift = At.Shift.AFTER))
    private void modernchat$clipEnd(ChatComponent.ChatGraphicsAccess access, int height, int ticks,
                                 ChatComponent.DisplayMode mode, CallbackInfo ci) {
        GuiGraphicsExtractor g = ChatRenderState.graphics();
        if (g != null && ChatLayoutState.clipRect() != null) {
            g.disableScissor();
            ChatLayoutState.setClipRect(null);
        }
    }

    /**
     * The scrollbar. Vanilla sizes it by line count and draws it beside the text column; the
     * modern look sizes it by real height (lines and gaps) and puts it at the screen's right edge:
     * a slim bar, blue while there are new messages below.
     */
    @WrapOperation(method = "extractRenderState(Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;IILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;fill(IIIII)V", ordinal = 2))
    private void modernchat$scrollbar(ChatComponent.ChatGraphicsAccess access, int x0, int y0, int x1, int y1, int color, Operation<Void> original) {
        // Modern: drawn after the text pass instead, every frame (vanilla only draws it while scrolled up).
        if (!Design.current().ownChrome()) original.call(access, x0, y0, x1, y1, color);
    }

    @Inject(method = "extractRenderState(Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;IILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/ChatComponent;forEachLine(Lnet/minecraft/client/gui/components/ChatComponent$AlphaCalculator;Lnet/minecraft/client/gui/components/ChatComponent$LineConsumer;)I",
                    ordinal = 1, shift = At.Shift.AFTER))
    private void modernchat$modernScrollbar(ChatComponent.ChatGraphicsAccess access, int height, int ticks,
                                         ChatComponent.DisplayMode mode, CallbackInfo ci) {
        if (!Design.current().ownChrome() || !isChatFocused()) return;
        float view = ChatLayoutState.limit();
        float content = ChatLayoutState.contentHeight();
        if (content <= view + 0.5f) return;
        float thumb = Math.max(12, view * view / content);
        float travel = view - thumb;
        float pos = Math.clamp(ChatLayoutState.scrolledPx() / (content - view), 0, 1) * travel;
        int bottom = ChatLayoutState.chatBottom() - Math.round(pos);
        int top = bottom - Math.round(thumb);
        int x = modernchat$rightEdgeX();
        int c = newMessageSinceScroll ? dev.rtmkrptn.modernchat.design.Chrome.SCROLL_NEW : dev.rtmkrptn.modernchat.design.Chrome.SCROLL_THUMB;
        access.fill(x, top + 1, x + 2, bottom - 1, c);
        access.fill(x + 1, top, x + 2, bottom, 0);
    }

    @WrapOperation(method = "extractRenderState(Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;IILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;fill(IIIII)V", ordinal = 3))
    private void modernchat$scrollbarEdge(ChatComponent.ChatGraphicsAccess access, int x0, int y0, int x1, int y1, int color, Operation<Void> original) {
        if (!Design.current().ownChrome()) original.call(access, x0, y0, x1, y1, color);
    }

    /** Chat-local x where a 2px bar ends S from the screen's right edge. */
    @Unique
    private static int modernchat$rightEdgeX() {
        GuiGraphicsExtractor g = ChatRenderState.graphics();
        if (g == null) return 330;
        org.joml.Matrix3x2f pose = g.pose();
        if (pose.m00() <= 0) return 330;
        return Math.round((g.guiWidth() - Space.S - pose.m20()) / pose.m00()) - 2;
    }

    @Inject(method = "scrollChat", at = @At("HEAD"), cancellable = true)
    private void modernchat$scrollWithGaps(int delta, CallbackInfo ci) {
        if (!Design.current().restyles()) return;
        ci.cancel();
        if (SmoothScroll.enabled()) {
            SmoothScroll.jumpBy(delta * (double) ModernChatClient.chatEntryHeight(Minecraft.getInstance()));
            modernchat$applySmoothScroll(false);
            return;
        }
        int max = ChatLayoutState.maxScroll(trimmedMessages, getLinesPerPage(),
                ModernChatClient.chatEntryHeight(Minecraft.getInstance()));
        chatScrollbarPos = Math.min(chatScrollbarPos + delta, max);
        if (chatScrollbarPos <= 0) {
            chatScrollbarPos = 0;
            newMessageSinceScroll = false;
        }
    }

    @Inject(method = "resetChatScroll", at = @At("HEAD"))
    private void modernchat$resetSmooth(CallbackInfo ci) {
        SmoothScroll.reset();
        ChatLayoutState.setResidual(0);
    }

    /**
     * Turns the pixel position into vanilla's line index plus the pixels past it. Called once a
     * frame ({@code advance}: also move the glide on) and after any jump.
     */
    @Unique
    private void modernchat$applySmoothScroll(boolean advance) {
        if (!SmoothScroll.enabled()) return;
        int lh = ModernChatClient.chatEntryHeight(Minecraft.getInstance());
        double max = ChatLayoutState.maxPx(trimmedMessages, getLinesPerPage(), lh);
        if (advance) SmoothScroll.tick(max);
        else SmoothScroll.jumpBy(0);
        double cur = Math.min(SmoothScroll.current(), max);
        int s = 0;
        double below = 0;
        while (s < trimmedMessages.size()) {
            int h = ChatLayoutState.span(trimmedMessages, s, lh);
            if (below + h > cur) break;
            below += h;
            s++;
        }
        chatScrollbarPos = s;
        // Whole screen pixels only, so text stays crisp.
        double scale = Minecraft.getInstance().getWindow().getGuiScale() * getScale();
        ChatLayoutState.setResidual((float) (Math.round((cur - below) * scale) / scale));
        if (cur <= 0) newMessageSinceScroll = false;
    }

    /** Smooth: vanilla's one-line nudge per new line would jump; the exact height is added below instead. */
    @WrapOperation(method = "addMessageToDisplayQueue",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/ChatComponent;scrollChat(I)V"))
    private void modernchat$noNudgeWhileSmooth(ChatComponent self, int delta, Operation<Void> original) {
        // Rebuilding the lines is not a new message: the view is held by its anchor instead.
        if (!SmoothScroll.enabled() && !modernchat$refreshing) original.call(self, delta);
    }

    @Unique
    private boolean modernchat$refreshing;
    @Unique
    private GuiMessage modernchat$anchor;
    /** How far into the anchor message the view's bottom is: pixels (smooth) or lines. */
    @Unique
    private double modernchat$anchorOffset;

    /**
     * The lines are rebuilt (a picture loaded, a setting changed): whatever the view is on stays
     * put, even if messages below it changed height. Remembers the message at the view's bottom.
     */
    @Inject(method = "refreshTrimmedMessages", at = @At("HEAD"))
    private void modernchat$anchorBeforeRefresh(CallbackInfo ci) {
        modernchat$refreshing = true;
        modernchat$anchor = null;
        boolean smooth = SmoothScroll.enabled();
        if (smooth ? SmoothScroll.current() <= 0 : chatScrollbarPos <= 0) return;
        int lh = ModernChatClient.chatEntryHeight(Minecraft.getInstance());
        double at = smooth ? SmoothScroll.current() : chatScrollbarPos;
        double below = 0;
        int i = 0;
        for (; i < trimmedMessages.size(); i++) {
            double h = smooth ? ChatLayoutState.span(trimmedMessages, i, lh) : 1;
            if (below + h > at) break;
            below += h;
        }
        if (i >= trimmedMessages.size()) return;
        GuiMessage anchor = trimmedMessages.get(i).parent();
        // Back to the message's first (lowest) line.
        while (i > 0 && trimmedMessages.get(i - 1).parent() == anchor) {
            i--;
            below -= smooth ? ChatLayoutState.span(trimmedMessages, i, lh) : 1;
        }
        modernchat$anchor = anchor;
        modernchat$anchorOffset = at - below;
    }

    @Inject(method = "refreshTrimmedMessages", at = @At("RETURN"))
    private void modernchat$anchorAfterRefresh(CallbackInfo ci) {
        modernchat$refreshing = false;
        GuiMessage anchor = modernchat$anchor;
        modernchat$anchor = null;
        if (anchor == null) return;
        boolean smooth = SmoothScroll.enabled();
        int lh = ModernChatClient.chatEntryHeight(Minecraft.getInstance());
        double below = 0;
        int i = 0;
        for (; i < trimmedMessages.size() && trimmedMessages.get(i).parent() != anchor; i++) {
            below += smooth ? ChatLayoutState.span(trimmedMessages, i, lh) : 1;
        }
        if (i >= trimmedMessages.size()) return;
        if (smooth) {
            SmoothScroll.jumpBy(below + modernchat$anchorOffset - SmoothScroll.current());
            modernchat$applySmoothScroll(false);
        } else {
            chatScrollbarPos = (int) Math.round(below + modernchat$anchorOffset);
        }
    }

    /** Keeps the view still when a message arrives while scrolled up: move up by exactly its height. */
    @Inject(method = "addMessageToDisplayQueue", at = @At("TAIL"))
    private void modernchat$holdViewOnNewMessage(GuiMessage message, CallbackInfo ci) {
        if (modernchat$refreshing || !SmoothScroll.enabled() || !isChatFocused() || SmoothScroll.current() <= 0) return;
        int lh = ModernChatClient.chatEntryHeight(Minecraft.getInstance());
        double added = 0;
        for (int i = 0; i < trimmedMessages.size() && trimmedMessages.get(i).parent() == message; i++) {
            added += ChatLayoutState.span(trimmedMessages, i, lh);
        }
        SmoothScroll.jumpBy(added);
        newMessageSinceScroll = true;
        modernchat$applySmoothScroll(false);
    }

    /** Opens the window in which the per-line hook may draw (see {@link ChatRenderState}). */
    //#if MC>=26.4
    //$$ @Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/gui/Font;ILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;Z)V",
    //$$         at = @At("HEAD"))
    //$$ private void modernchat$beginRender(GuiGraphicsExtractor graphics, Font font, int ticks,
    //$$                                  ChatComponent.DisplayMode mode, boolean changeCursor, CallbackInfo ci) {
    //#else
    @Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/gui/Font;IIILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;Z)V",
            at = @At("HEAD"))
    private void modernchat$beginRender(GuiGraphicsExtractor graphics, Font font, int ticks, int mouseX, int mouseY,
                                     ChatComponent.DisplayMode mode, boolean changeCursor, CallbackInfo ci) {
    //#endif
        ChatRenderState.begin(graphics);
        if (SmoothScroll.enabled() && isChatFocused()) modernchat$applySmoothScroll(true);
    }

    //#if MC>=26.4
    //$$ @Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/gui/Font;ILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;Z)V",
    //$$         at = @At("TAIL"))
    //$$ private void modernchat$endRender(GuiGraphicsExtractor graphics, Font font, int ticks,
    //$$                                  ChatComponent.DisplayMode mode, boolean changeCursor, CallbackInfo ci) {
    //#else
    @Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/gui/Font;IIILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;Z)V",
            at = @At("TAIL"))
    private void modernchat$endRender(GuiGraphicsExtractor graphics, Font font, int ticks, int mouseX, int mouseY,
                                   ChatComponent.DisplayMode mode, boolean changeCursor, CallbackInfo ci) {
    //#endif
        // Media kept outside its message, drawn once, after the chat it may move from or to.
        dev.rtmkrptn.modernchat.module.stage.MediaStage.draw(graphics);
        ChatRenderState.end();
    }

    /** Anti-spam: a message repeated too often is not shown at all. */
    @Inject(method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/multiplayer/chat/GuiMessageSource;Lnet/minecraft/client/multiplayer/chat/GuiMessageTag;)V",
            at = @At("HEAD"), cancellable = true)
    private void modernchat$antiSpam(Component message, net.minecraft.network.chat.MessageSignature signature,
                                  net.minecraft.client.multiplayer.chat.GuiMessageSource source,
                                  net.minecraft.client.multiplayer.chat.GuiMessageTag tag, CallbackInfo ci) {
        if (dev.rtmkrptn.modernchat.chat.AntiSpam.hide(message)) ci.cancel();
    }

    /** Every message, player or system, passes through here before it becomes a GuiMessage. */
    @ModifyVariable(method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/multiplayer/chat/GuiMessageSource;Lnet/minecraft/client/multiplayer/chat/GuiMessageTag;)V",
            at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private Component modernchat$decorateIncoming(Component message) {
        ChatMessages.Restyled restyled = ChatMessages.restyle(message);
        // Colour emoji are applied when lines are laid out (GuiMessageMixin), so the setting
        // switches every message, old ones too.
        Component out = MediaLinks.decorateIncoming(restyled.content());
        ChatMessages.remember(out, restyled.meta(), message);
        return out;
    }

    /**
     * Vanilla's per-line background: a black strip across the whole chat width. With the modern
     * look on, each line instead draws its slice of a rounded card that hugs the message.
     */
    @Inject(method = "lambda$extractRenderState$1", at = @At("HEAD"), cancellable = true)
    private static void modernchat$cardBackground(int chatBottom, int entryHeight, ChatComponent.ChatGraphicsAccess access,
                                               int width, float backgroundOpacity, GuiMessage.Line line, int index,
                                               float alpha, CallbackInfo ci) {
        ci.cancel();
        if (ChatView.driving()) {
            // The whole message's background at once, already moved into its place, x included
            // (see ChatView.forEach); line is its bottom line.
            ChatView.Node node = ChatView.current();
            int bottom = chatBottom;
            int top = bottom - entryHeight * (node != null ? node.lines() : 1);
            dev.rtmkrptn.modernchat.module.feed.Feed.drawMessage(access, top, bottom, width, line, alpha);
            return;
        }
        // The background moves and fades with its text (see FadeCollapse and ChatLineConsumerMixin).
        float drop = dev.rtmkrptn.modernchat.chat.FadeCollapse.drop(ChatLayoutState.passScroll(), index);
        float shown = dev.rtmkrptn.modernchat.chat.FadeCollapse.alpha(line, alpha);
        boolean clipped = dev.rtmkrptn.modernchat.chat.FadeCollapse.pushClip(ChatRenderState.graphics(), index);
        if (drop != 0) access.updatePose(m -> m.translate(0, drop));
        int bottom = chatBottom - index * entryHeight;
        int top = bottom - entryHeight;
        if (!Design.current().restyles()) {
            dev.rtmkrptn.modernchat.module.feed.Feed.drawSlice(access, top, bottom, width, line, shown);
        } else if (ChatLayoutState.fits(index)) {
            boolean moved = ChatLayoutState.push(access, index, line);
            dev.rtmkrptn.modernchat.module.feed.Feed.drawSlice(access, top, bottom, width, line, shown);
            if (moved) ChatLayoutState.pop(access, index, line);
        }
        if (drop != 0) access.updatePose(m -> m.translate(0, -drop));
        if (clipped) dev.rtmkrptn.modernchat.chat.FadeCollapse.popClip(ChatRenderState.graphics());
    }
}
