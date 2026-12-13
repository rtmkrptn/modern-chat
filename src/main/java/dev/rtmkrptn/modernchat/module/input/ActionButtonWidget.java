package dev.rtmkrptn.modernchat.module.input;

import dev.rtmkrptn.modernchat.api.ChatActions;
import dev.rtmkrptn.modernchat.design.Design;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;

/**
 * A button of the input bar where the chat style draws its own bar: the design system draws it
 * from its element (see InputBar#element). Its message is the action's label, for narration and tests.
 */
final class ActionButtonWidget extends Button {
    private final ChatActions.Action action;
    private final InputBar bar;

    ActionButtonWidget(int x, int y, int width, int height, ChatActions.Action action, InputBar bar) {
        super(x, y, width, height, action.label(), b -> bar.press(action, x + width / 2), DEFAULT_NARRATION);
        this.action = action;
        this.bar = bar;
        setTooltip(Tooltip.create(bar.tooltip(action)));
    }

    @Override
    //#if MC>=26.4
    //$$ protected void extractContents(GuiGraphicsExtractor g) {
    //#else
    protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
    //#endif
        active = action.state() != ChatActions.State.UNAVAILABLE;
        Design.current().drawBarButton(g, bar.element(action, isHovered() || isFocused()), getX(), getY(), getWidth(), getHeight());
    }
}
