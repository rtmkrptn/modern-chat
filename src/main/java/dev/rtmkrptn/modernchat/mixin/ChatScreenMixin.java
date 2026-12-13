package dev.rtmkrptn.modernchat.mixin;

import dev.rtmkrptn.modernchat.design.Design;
import dev.rtmkrptn.modernchat.design.Space;

import com.mojang.blaze3d.platform.InputConstants;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.rtmkrptn.modernchat.ModernChatClient;
import dev.rtmkrptn.modernchat.chat.ChatIconButton;
import dev.rtmkrptn.modernchat.chat.ChatIcons;
import dev.rtmkrptn.modernchat.chat.ChatMessages;
import dev.rtmkrptn.modernchat.OutgoingMessage;
import dev.rtmkrptn.modernchat.coords.CoordinateShare;
import dev.rtmkrptn.modernchat.emoji.EmojiCompleter;
import dev.rtmkrptn.modernchat.emoji.EmojiRegistry;
import dev.rtmkrptn.modernchat.media.MediaLinks;
import dev.rtmkrptn.modernchat.media.MediaRef;
import dev.rtmkrptn.modernchat.media.MediaRegistry;
import dev.rtmkrptn.modernchat.screen.SettingsScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import dev.rtmkrptn.modernchat.render.ChatRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/**
 * Everything Modern Chat adds to the chat screen:
 * <ul>
 *   <li>a toolbar above the input: Emoji, Clipboard, Coords, Settings</li>
 *   <li>an emoji suggestion popup while typing {@code :name} (Tab or click to insert, arrows to choose)</li>
 *   <li>handling for clicks on Modern Chat's own {@code [Image]} markers</li>
 *   <li>outgoing {@code :shortcode:} / {@code :coords:} expansion</li>
 * </ul>
 */
@Mixin(ChatScreen.class)
public abstract class ChatScreenMixin extends Screen {
    @Unique
    private static final int ROW_HEIGHT = 12;
    @Unique
    private static final int TOOLBAR_HEIGHT = 16;

    @Shadow
    protected EditBox input;

    @Shadow
    private boolean handleComponentClicked(Style style, boolean insert) {
        throw new AssertionError();
    }

    @Unique
    private int modernchat$selected;
    @Unique
    private @Nullable String modernchat$lastPrefix;
    /** The emoji picker while it is open. */
    @Unique
    private dev.rtmkrptn.modernchat.chat.@Nullable EmojiPopup modernchat$emoji;
    /** Where the picker opens: x of the emoji button's centre, and the y its bottom sits on. */
    @Unique
    private int modernchat$emojiCenterX;
    @Unique
    private int modernchat$emojiBottom;
    @Unique
    private dev.rtmkrptn.modernchat.chat.@Nullable ClipboardPopup modernchat$clip;
    @Unique
    private int modernchat$clipCenterX;

    protected ChatScreenMixin(Component title) {
        super(title);
    }

    // ---- toolbar ----------------------------------------------------------------------------

    @Inject(method = "init", at = @At("TAIL"))
    private void modernchat$addToolbar(CallbackInfo ci) {
        dev.rtmkrptn.modernchat.chat.ChatSelection.clear();
        // Emoji sequences (👨‍🦲, families, flags) as one colour glyph in the text box too.
        dev.rtmkrptn.modernchat.emoji.ColorEmoji.markInput(input);
        input.addFormatter((text, offset) -> input.getValue().startsWith("/") ? null
                : dev.rtmkrptn.modernchat.emoji.ColorEmoji.formatInput(text, this.font));
        Minecraft mc = this.minecraft;
        boolean coordsAllowed = CoordinateShare.allowed(mc);
        String coordsTip = dev.rtmkrptn.modernchat.Lang.t(coordsAllowed ? "toolbar.coords.tip" : "toolbar.coords.hidden");
        String reopenQuery = modernchat$emoji != null ? modernchat$emoji.query() : null;
        if (modernchat$emoji != null) modernchat$emoji.close();
        modernchat$emoji = null;
        boolean reopenClip = modernchat$clip != null || ModernChatClient.consumeOpenClipboardRequest();
        if (modernchat$clip != null) modernchat$clip.close();
        modernchat$clip = null;
        Runnable emoji = () -> modernchat$toggleEmoji(null);
        Runnable clipboard = this::modernchat$toggleClip;
        Runnable coords = () -> {
            String text = CoordinateShare.format(mc);
            if (text != null) {
                input.insertText(text);
                setFocused(input);
            }
        };
        Runnable settings = () -> dev.rtmkrptn.modernchat.compat.Mc.setScreen(new SettingsScreen(() -> ModernChatClient.reopenChat(mc, input.getValue())));

        if (Design.current().ownChrome()) {
            // Icons inside the input bar, right-aligned; the text box gives them room.
            // Bar: x 2..width-2, y height-16..height-2 (see modernchat$inputBar). Icons sit S inside
            // its right edge; text starts M inside its left edge. The bar's inside (inside its 1px
            // border) is rows height-15..height-3; a text row is 8 tall with its shadow, so it
            // starts at height-13 to leave 2px above and below.
            int size = 14;
            int y = this.height - 15;
            int x = this.width - 2 - Space.S - size;
            addRenderableWidget(new ChatIconButton(x, y, size, 12, ChatIcons.Icon.SETTINGS, dev.rtmkrptn.modernchat.Lang.t("toolbar.settings"), dev.rtmkrptn.modernchat.Lang.t("toolbar.settings.tip"), b -> settings.run()));
            x -= size;
            ChatIconButton pin = addRenderableWidget(new ChatIconButton(x, y, size, 12, ChatIcons.Icon.COORDS, dev.rtmkrptn.modernchat.Lang.t("toolbar.coords"), coordsTip, b -> coords.run()));
            pin.active = coordsAllowed;
            x -= size;
            addRenderableWidget(new ChatIconButton(x, y, size, 12, ChatIcons.Icon.CLIPBOARD, dev.rtmkrptn.modernchat.Lang.t("toolbar.clipboard"), dev.rtmkrptn.modernchat.Lang.t("toolbar.clipboard.tip"), b -> clipboard.run()));
            modernchat$clipCenterX = x + size / 2;
            x -= size;
            addRenderableWidget(new ChatIconButton(x, y, size, 12, ChatIcons.Icon.EMOJI, dev.rtmkrptn.modernchat.Lang.t("toolbar.emoji"), dev.rtmkrptn.modernchat.Lang.t("toolbar.emoji.tip"), b -> emoji.run()));
            input.setX(2 + Space.M);
            input.setY(this.height - 13);
            input.setWidth(x - Space.M - input.getX());
            modernchat$emojiCenterX = x + size / 2;
            modernchat$emojiBottom = this.height - 16 - Space.S;
            modernchat$reopenEmoji(reopenQuery);
            if (reopenClip) modernchat$toggleClip();
            return;
        }

        int y = this.height - 14 - TOOLBAR_HEIGHT - 2;
        int right = this.width - 2;
        right = modernchat$button(right, y, dev.rtmkrptn.modernchat.Lang.t("toolbar.settings"), dev.rtmkrptn.modernchat.Lang.t("toolbar.settings.tip"), b -> settings.run());
        Button coordsButton = modernchat$buttonRef(right, y, dev.rtmkrptn.modernchat.Lang.t("toolbar.coords"), coordsTip, b -> coords.run());
        coordsButton.active = coordsAllowed;
        right = coordsButton.getX() - 2;
        Button clipButton = modernchat$buttonRef(right, y, dev.rtmkrptn.modernchat.Lang.t("toolbar.clipboard"), dev.rtmkrptn.modernchat.Lang.t("toolbar.clipboard.tip"), b -> clipboard.run());
        modernchat$clipCenterX = clipButton.getX() + clipButton.getWidth() / 2;
        right = clipButton.getX() - 2;
        Button emojiButton = modernchat$buttonRef(right, y, dev.rtmkrptn.modernchat.Lang.t("toolbar.emoji"), dev.rtmkrptn.modernchat.Lang.t("toolbar.emoji.tip"), b -> emoji.run());
        modernchat$emojiCenterX = emojiButton.getX() + emojiButton.getWidth() / 2;
        modernchat$emojiBottom = y - 2;
        modernchat$reopenEmoji(reopenQuery);
        if (reopenClip) modernchat$toggleClip();
    }

    /** Opens or closes the clipboard popup above its button; it takes the emoji picker's place. */
    @Unique
    private void modernchat$toggleClip() {
        if (modernchat$clip != null) {
            modernchat$closeClip();
            return;
        }
        if (modernchat$emoji != null) modernchat$closeEmoji();
        int w = dev.rtmkrptn.modernchat.chat.ClipboardPopup.WIDTH;
        int x = Math.max(2, Math.min(modernchat$clipCenterX - w / 2, this.width - 2 - w));
        int y = Math.max(2, modernchat$emojiBottom - dev.rtmkrptn.modernchat.chat.ClipboardPopup.HEIGHT);
        // Picking an entry pastes it at the cursor and closes the popup, like a paste.
        modernchat$clip = new dev.rtmkrptn.modernchat.chat.ClipboardPopup(this.font, x, y, text -> {
            modernchat$closeClip();
            input.insertText(text.replaceAll("\\s*\\R\\s*", " "));
        });
        input.setFocused(false);
    }

    @Unique
    private void modernchat$closeClip() {
        if (modernchat$clip != null) modernchat$clip.close();
        modernchat$clip = null;
        input.setFocused(true);
        setFocused(input);
    }

    /** After a resize (init runs again), or when asked to open with the chat. */
    @Unique
    private void modernchat$reopenEmoji(@Nullable String query) {
        if (query != null || ModernChatClient.consumeOpenEmojiRequest()) modernchat$toggleEmoji(query == null ? "" : query);
    }

    @Unique
    private void modernchat$toggleEmoji(@Nullable String query) {
        if (modernchat$emoji != null && query == null) {
            modernchat$closeEmoji();
            return;
        }
        if (modernchat$clip != null) modernchat$closeClip();
        int w = dev.rtmkrptn.modernchat.chat.EmojiPopup.WIDTH;
        int x = Math.max(2, Math.min(modernchat$emojiCenterX - w / 2, this.width - 2 - w));
        int y = Math.max(2, modernchat$emojiBottom - dev.rtmkrptn.modernchat.chat.EmojiPopup.HEIGHT);
        // Picking an emoji types it and leaves the picker open for more.
        modernchat$emoji = new dev.rtmkrptn.modernchat.chat.EmojiPopup(this.font, x, y, query == null ? "" : query,
                e -> input.insertText(e.text()), gif -> {
            // Picking a GIF sends it at once, then the chat closes just as after sending text.
            // It goes through vanilla's own Enter path, so everything after sending is the same.
            modernchat$closeEmoji();
            input.setValue(gif.shareUrl());
            this.keyPressed(dev.rtmkrptn.modernchat.compat.Mc.keyEvent(InputConstants.KEY_RETURN, 0, 0));
        });
        input.setFocused(false);
    }

    @Unique
    private void modernchat$closeEmoji() {
        if (modernchat$emoji != null) modernchat$emoji.close();
        modernchat$emoji = null;
        input.setFocused(true);
        setFocused(input);
    }

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    //#if MC>=26.4
    //$$ private void modernchat$drawEmojiPicker(GuiGraphicsExtractor graphics, CallbackInfo ci) {
    //$$     int mouseX = graphics.mouseX(), mouseY = graphics.mouseY();
    //$$     float partialTick = graphics.partialTicks();
    //#else
    private void modernchat$drawEmojiPicker(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
    //#endif
        dev.rtmkrptn.modernchat.chat.ChatSelection.tick();
        // In the input bar, just left of the toolbar icons (Modern/Messenger), or at its right end.
        int copiedRight = Design.current().ownChrome() ? this.width - 2 - Space.S - 4 * 14 - 2 : this.width - 4;
        dev.rtmkrptn.modernchat.chat.ChatSelection.drawCopied(graphics, copiedRight, this.height);
        if (modernchat$clip != null) {
            graphics.nextStratum();
            modernchat$clip.render(graphics, mouseX, mouseY, partialTick);
        }
        if (modernchat$emoji == null) return;
        graphics.nextStratum();
        modernchat$emoji.render(graphics, mouseX, mouseY, partialTick);
    }

    /**
     * Pressing on chat text starts a possible selection (see ChatSelection); the click still goes
     * on to vanilla, so links and pictures work. Double-click selects a word.
     */
    @Inject(method = "mouseClicked", at = @At("HEAD"))
    private void modernchat$startSelection(MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
        // The left button is 1 here (InputConstants), not GLFW's 0.
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return;
        if ((modernchat$emoji != null && modernchat$emoji.contains(event.x(), event.y()))
                || (modernchat$clip != null && modernchat$clip.contains(event.x(), event.y()))) return;
        dev.rtmkrptn.modernchat.chat.ChatSelection.press(event.x(), event.y(), doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (dev.rtmkrptn.modernchat.chat.ChatSelection.drag(event.x(), event.y())) return true;
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dev.rtmkrptn.modernchat.chat.ChatSelection.release();
        return super.mouseReleased(event);
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void modernchat$clickEmojiPicker(MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
        if (modernchat$clip != null) {
            if (modernchat$clip.mouseClicked(event.x(), event.y())) {
                cir.setReturnValue(true);
                return;
            }
            // A click elsewhere closes it; its own button toggles it itself.
            boolean onButton = Math.abs(event.x() - modernchat$clipCenterX) <= 7 && event.y() >= modernchat$emojiBottom;
            if (!onButton) modernchat$closeClip();
        }
        if (modernchat$emoji == null) return;
        if (modernchat$emoji.mouseClicked(event.x(), event.y(), false)) {
            cir.setReturnValue(true);
            return;
        }
        // A click elsewhere closes the picker; the emoji button toggles it itself.
        boolean onButton = Math.abs(event.x() - modernchat$emojiCenterX) <= 7 && event.y() >= modernchat$emojiBottom;
        if (!onButton) modernchat$closeEmoji();
    }

    @Inject(method = "mouseScrolled", at = @At("HEAD"), cancellable = true)
    private void modernchat$scrollEmojiPicker(double x, double y, double scrollX, double scrollY, CallbackInfoReturnable<Boolean> cir) {
        if (modernchat$emoji != null && modernchat$emoji.contains(x, y)) {
            modernchat$emoji.mouseScrolled(scrollY);
            cir.setReturnValue(true);
        } else if (modernchat$clip != null && modernchat$clip.contains(x, y)) {
            modernchat$clip.mouseScrolled(scrollY);
            cir.setReturnValue(true);
        }
    }

    /** While the picker is open, typing goes to its search field. ChatScreen has no charTyped of its own. */
    @Override
    public boolean charTyped(net.minecraft.client.input.CharacterEvent event) {
        if (modernchat$emoji != null) {
            modernchat$emoji.charTyped(event);
            return true;
        }
        if (modernchat$clip != null) {
            modernchat$clip.charTyped(event);
            return true;
        }
        return super.charTyped(event);
    }

    /** The input bar: a rounded, outlined bar in place of vanilla's flat black strip. */
    @WrapOperation(method = "extractRenderState",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;fill(IIIII)V", ordinal = 0))
    private void modernchat$inputBar(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1, int color, Operation<Void> original) {
        if (!Design.current().ownChrome()) {
            original.call(graphics, x0, y0, x1, y1, color);
            return;
        }
        modernchat$roundedPanel(graphics, x0, this.height - 16, x1, this.height - 2, dev.rtmkrptn.modernchat.design.Chrome.BAR, dev.rtmkrptn.modernchat.design.Chrome.BORDER);
    }

    /** A panel with a 1px border and the corner pixels left out. */
    @Unique
    private static void modernchat$roundedPanel(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1, int fill, int border) {
        graphics.fill(x0 + 1, y0, x1 - 1, y0 + 1, border);
        graphics.fill(x0 + 1, y1 - 1, x1 - 1, y1, border);
        graphics.fill(x0, y0 + 1, x0 + 1, y1 - 1, border);
        graphics.fill(x1 - 1, y0 + 1, x1, y1 - 1, border);
        graphics.fill(x0 + 1, y0 + 1, x1 - 1, y1 - 1, fill);
    }

    /** "Message" placeholder; vanilla only shows an edit box hint while it is not focused. */
    @Inject(method = "extractRenderState", at = @At("TAIL"))
    //#if MC>=26.4
    //$$ private void modernchat$placeholder(GuiGraphicsExtractor graphics, CallbackInfo ci) {
    //#else
    private void modernchat$placeholder(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
    //#endif
        if (!Design.current().ownChrome() || input == null || !input.getValue().isEmpty()) return;
        graphics.text(this.font, dev.rtmkrptn.modernchat.Lang.t("input.placeholder"), input.getX() + 7, input.getY(), dev.rtmkrptn.modernchat.design.Chrome.PLACEHOLDER, false);
    }

    /** Adds a button whose right edge is at {@code right}; returns the next free right edge. */
    @Unique
    private int modernchat$button(int right, int y, String label, String tooltip, Button.OnPress onPress) {
        return modernchat$buttonRef(right, y, label, tooltip, onPress).getX() - 2;
    }

    @Unique
    private Button modernchat$buttonRef(int right, int y, String label, String tooltip, Button.OnPress onPress) {
        int w = this.font.width(label) + 10;
        return addRenderableWidget(Button.builder(Component.literal(label), onPress)
                .bounds(right - w, y, w, TOOLBAR_HEIGHT)
                .tooltip(Tooltip.create(Component.literal(tooltip)))
                .build());
    }

    // ---- emoji suggestion popup -------------------------------------------------------------

    @Unique
    private EmojiCompleter.@Nullable Match modernchat$popup() {
        if (input == null) return null;
        EmojiCompleter.Match m = EmojiCompleter.find(input.getValue(), input.getCursorPosition(), 2);
        if (m == null) {
            modernchat$lastPrefix = null;
            return null;
        }
        if (!m.prefix().equals(modernchat$lastPrefix)) {
            modernchat$lastPrefix = m.prefix();
            modernchat$selected = 0;
        }
        modernchat$selected = Math.floorMod(modernchat$selected, m.names().size());
        return m;
    }

    /** x, y, width of the popup; rows go upward from just above the input box. */
    @Unique
    private int[] modernchat$popupRect(EmojiCompleter.Match m) {
        int w = 0;
        for (String name : m.names()) w = Math.max(w, this.font.width(modernchat$row(name)));
        w += 8;
        int h = m.names().size() * ROW_HEIGHT + 2;
        int x = 4 + this.font.width(input.getValue().substring(0, m.tokenStart())) - 2;
        x = Math.max(2, Math.min(x, this.width - w - 2));
        // Modern: the panel (1px border around the rows) floats S above the input bar.
        int y = (Design.current().ownChrome() ? this.height - 16 - Space.S - 1 : this.height - 15) - h;
        return new int[]{x, y, w, h};
    }

    @Unique
    private static Component modernchat$row(String name) {
        String text = EmojiRegistry.get(name) + "  :" + name + ":";
        return dev.rtmkrptn.modernchat.emoji.ColorEmoji.text(text, Style.EMPTY);
    }

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    //#if MC>=26.4
    //$$ private void modernchat$drawPopup(GuiGraphicsExtractor graphics, CallbackInfo ci) {
    //$$     int mouseX = graphics.mouseX(), mouseY = graphics.mouseY();
    //#else
    private void modernchat$drawPopup(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
    //#endif
        EmojiCompleter.Match m = modernchat$popup();
        if (m == null || modernchat$emoji != null || modernchat$clip != null) return;
        int[] r = modernchat$popupRect(m);
        int x = r[0], y = r[1], w = r[2], h = r[3];
        graphics.nextStratum();
        if (Design.current().ownChrome()) {
            modernchat$roundedPanel(graphics, x - 1, y - 1, x + w + 1, y + h + 1, dev.rtmkrptn.modernchat.design.Chrome.BAR, dev.rtmkrptn.modernchat.design.Chrome.BORDER);
        } else {
            graphics.fill(x, y, x + w, y + h, dev.rtmkrptn.modernchat.design.Chrome.VANILLA_SUGGESTIONS);
            graphics.fill(x, y, x + w, y + 1, dev.rtmkrptn.modernchat.design.Chrome.VANILLA_SUGGESTIONS_EDGE);
        }
        List<String> names = m.names();
        for (int i = 0; i < names.size(); i++) {
            int ry = y + 1 + i * ROW_HEIGHT;
            boolean hovered = mouseX >= x && mouseX < x + w && mouseY >= ry && mouseY < ry + ROW_HEIGHT;
            if (i == modernchat$selected || hovered) {
                graphics.fill(x, ry, x + w, ry + ROW_HEIGHT, i == modernchat$selected ? dev.rtmkrptn.modernchat.design.Chrome.SUGGESTION_SELECTED : dev.rtmkrptn.modernchat.design.Chrome.SUGGESTION);
            }
            graphics.text(this.font, modernchat$row(names.get(i)), x + 4, ry + 2, dev.rtmkrptn.modernchat.design.Chrome.TEXT, false);
        }
    }

    // ---- pictures in chat --------------------------------------------------------------------

    /** Clicking a picture acts like clicking the link it came from: vanilla's "open link?" screen. */
    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void modernchat$clickPicture(MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT || modernchat$popup() != null) return;
        ChatRenderState.DrawnPicture picture = ChatRenderState.pictureAt(event.x(), event.y());
        if (picture != null && handleComponentClicked(picture.link(), false)) cir.setReturnValue(true);
    }

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    //#if MC>=26.4
    //$$ private void modernchat$hoverPicture(GuiGraphicsExtractor graphics, CallbackInfo ci) {
    //$$     int mouseX = graphics.mouseX(), mouseY = graphics.mouseY();
    //#else
    private void modernchat$hoverPicture(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
    //#endif
        if (modernchat$emoji == null && modernchat$clip == null && modernchat$popup() == null) {
            dev.rtmkrptn.modernchat.chat.MediaPreview.draw(graphics, this.font, mouseX, mouseY, this.width, this.height);
        }
        ChatRenderState.DrawnPicture picture = ChatRenderState.pictureAt(mouseX, mouseY);
        if (picture == null || modernchat$popup() != null) return;
        graphics.requestCursor(CursorTypes.POINTING_HAND);
        if (picture.link().getHoverEvent() instanceof HoverEvent.ShowText(Component text)) {
            graphics.setTooltipForNextFrame(Tooltip.splitTooltip(this.minecraft, text), mouseX, mouseY);
        }
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void modernchat$clickPopup(MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
        EmojiCompleter.Match m = modernchat$popup();
        if (m == null) return;
        int[] r = modernchat$popupRect(m);
        double mx = event.x(), my = event.y();
        if (mx < r[0] || mx >= r[0] + r[2] || my < r[1] || my >= r[1] + r[3]) return;
        int row = (int) ((my - r[1] - 1) / ROW_HEIGHT);
        if (row >= 0 && row < m.names().size()) {
            EmojiCompleter.accept(input, m, m.names().get(row));
            setFocused(input);
        }
        cir.setReturnValue(true);
    }

    // ---- keys -------------------------------------------------------------------------------

    /** The wheel amount as it arrived: vanilla clamps it to 1 and multiplies it by 7 in place. */
    @Unique
    private double modernchat$rawScrollY;

    @Inject(method = "mouseScrolled", at = @At("HEAD"))
    private void modernchat$rememberRawScroll(double x, double y, double scrollX, double scrollY,
                                           org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> cir) {
        modernchat$rawScrollY = scrollY;
    }

    /**
     * Smooth scrolling: a fixed number of pixels per unit of wheel movement, whatever the size of
     * the messages; trackpads send fractions, so they move a few pixels at a time.
     */
    @WrapOperation(method = "mouseScrolled",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/ChatComponent;scrollChat(I)V"))
    private void modernchat$smoothWheel(net.minecraft.client.gui.components.ChatComponent chat, int lines, Operation<Void> original) {
        double scrollY = modernchat$rawScrollY;
        if (!dev.rtmkrptn.modernchat.chat.SmoothScroll.enabled()) {
            original.call(chat, lines);
            return;
        }
        int lh = dev.rtmkrptn.modernchat.ModernChatClient.chatEntryHeight(net.minecraft.client.Minecraft.getInstance());
        dev.rtmkrptn.modernchat.chat.SmoothScroll.scrollBy(Math.clamp(scrollY, -10, 10) * dev.rtmkrptn.modernchat.chat.SmoothScroll.LINES_PER_NOTCH * lh);
    }

    /** Page Up / Page Down glide too. */
    @WrapOperation(method = "keyPressed",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/ChatComponent;scrollChat(I)V"))
    private void modernchat$smoothPage(net.minecraft.client.gui.components.ChatComponent chat, int lines, Operation<Void> original) {
        if (!dev.rtmkrptn.modernchat.chat.SmoothScroll.enabled()) {
            original.call(chat, lines);
            return;
        }
        dev.rtmkrptn.modernchat.chat.SmoothScroll.scrollBy(lines * (double) dev.rtmkrptn.modernchat.ModernChatClient.chatEntryHeight(net.minecraft.client.Minecraft.getInstance()));
    }

    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void modernchat$onKey(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
        int key = event.key();
        // Enter only ever sends the message: not a picker choice, not the last clicked toolbar
        // button (a focused button would otherwise take it). Vanilla then sends as usual. With
        // the :emoji suggestions open, the highlighted one goes in first, so what is sent is
        // the emoji the list showed, not the half-typed :code.
        if (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER) {
            if (modernchat$emoji == null && modernchat$clip == null) {
                EmojiCompleter.Match suggestion = modernchat$popup();
                if (suggestion != null) EmojiCompleter.accept(input, suggestion, suggestion.names().get(modernchat$selected));
            }
            if (modernchat$emoji != null) modernchat$closeEmoji();
            if (modernchat$clip != null) modernchat$closeClip();
            setFocused(input);
            input.setFocused(true);
            return;
        }
        // Ctrl/Cmd+C copies selected chat text, unless text in the input box is selected. The
        // game's own copy check follows the keyboard layout (Russian included); the physical C
        // key with Ctrl or Cmd counts too.
        boolean ctrlOrCmd = event.hasControlDownWithQuirk() || event.hasControlDown();
        boolean copyKey = event.isCopy() || (key == InputConstants.KEY_C && ctrlOrCmd);
        if (copyKey) dev.rtmkrptn.modernchat.chat.ChatSelection.debug("copy key: key=" + key
                + " mods=" + event.modifiers() + " inputSelected=" + !input.getHighlighted().isEmpty()
                + " popup=" + (modernchat$emoji != null || modernchat$clip != null));
        if (copyKey && input.getHighlighted().isEmpty()
                && modernchat$emoji == null && modernchat$clip == null && dev.rtmkrptn.modernchat.chat.ChatSelection.copy()) {
            cir.setReturnValue(true);
            return;
        }
        if (key == InputConstants.KEY_V && event.hasControlDownWithQuirk() && event.hasShiftDown()) {
            modernchat$toggleClip();
            cir.setReturnValue(true);
            return;
        }
        if (modernchat$emoji != null) {
            // Escape closes the picker, not the chat; everything else is for its search field.
            if (!modernchat$emoji.keyPressed(event)) modernchat$closeEmoji();
            cir.setReturnValue(true);
            return;
        }
        if (modernchat$clip != null) {
            if (!modernchat$clip.keyPressed(event)) modernchat$closeClip();
            cir.setReturnValue(true);
            return;
        }
        EmojiCompleter.Match popup = modernchat$popup();

        if (popup != null && (key == InputConstants.KEY_UP || key == InputConstants.KEY_DOWN)) {
            modernchat$selected += key == InputConstants.KEY_DOWN ? 1 : -1;
            cir.setReturnValue(true);
            return;
        }

    }

    // ---- outgoing text and [Image] clicks --------------------------------------------------

    /** Outbound: expand :shortcodes: and :coords: before the message is signed and sent. */
    @ModifyVariable(method = "handleChatInput", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private String modernchat$expandOutgoing(String message) {
        return OutgoingMessage.process(message);
    }

    /** Clicks on Modern Chat's own [Image] markers are handled here and never reach the server. */
    @Inject(method = "handleComponentClicked", at = @At("HEAD"), cancellable = true)
    private void modernchat$onMediaClick(Style style, boolean insert, CallbackInfoReturnable<Boolean> cir) {
        if (style == null) return;
        // Another mod's media (a registered link scheme): its click, never a browser.
        if (style.getClickEvent() instanceof net.minecraft.network.chat.ClickEvent.OpenUrl(java.net.URI uri)) {
            var source = dev.rtmkrptn.modernchat.api.ChatMediaSources.get(uri);
            if (source != null) {
                source.onClick(uri);
                cir.setReturnValue(true);
                return;
            }
        }
        MediaRef ref = MediaLinks.refFromClick(style.getClickEvent());
        if (ref == null) return;
        MediaRegistry.onClicked(ref);
        cir.setReturnValue(true);
    }
}
