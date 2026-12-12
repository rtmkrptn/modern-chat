package dev.rtmkrptn.modernchat.chat;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;

/**
 * A flat icon button that sits inside the chat input bar: just the icon (see ChatIcons), with a soft rounded
 * highlight on hover. Its message is the plain label ("Emoji"), used for narration and tests.
 */
public class ChatIconButton extends Button {
    private final ChatIcons.Icon icon;

    public ChatIconButton(int x, int y, int width, int height, ChatIcons.Icon icon, String label, String tooltip,
                          Consumer<ChatIconButton> onPress) {
        super(x, y, width, height, Component.literal(label), b -> onPress.accept((ChatIconButton) b), DEFAULT_NARRATION);
        this.icon = icon;
        setTooltip(Tooltip.create(Component.literal(tooltip)));
    }

    @Override
    //#if MC>=26.4
    //$$ protected void extractContents(GuiGraphicsExtractor g) {
    //#else
    protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
    //#endif
        int x0 = getX();
        int y0 = getY();
        int x1 = x0 + getWidth();
        int y1 = y0 + getHeight();
        if (active && (isHovered() || isFocused())) {
            int hover = dev.rtmkrptn.modernchat.design.Chrome.HOVER_WASH;
            g.fill(x0 + 1, y0, x1 - 1, y1, hover);
            g.fill(x0, y0 + 1, x0 + 1, y1 - 1, hover);
            g.fill(x1 - 1, y0 + 1, x1, y1 - 1, hover);
        }
        int color = !active ? dev.rtmkrptn.modernchat.design.Chrome.ICON_DISABLED : (isHovered() || isFocused()) ? dev.rtmkrptn.modernchat.design.Chrome.TEXT : dev.rtmkrptn.modernchat.design.Chrome.ICON;
        ChatIcons.draw(g, icon, x0 + (getWidth() - ChatIcons.SIZE) / 2, y0 + (getHeight() - ChatIcons.SIZE) / 2, color);
    }
}
