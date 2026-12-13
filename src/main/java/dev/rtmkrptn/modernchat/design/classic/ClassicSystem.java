package dev.rtmkrptn.modernchat.design.classic;

import dev.rtmkrptn.modernchat.design.DesignSystem;
import dev.rtmkrptn.modernchat.design.Look;
import dev.rtmkrptn.modernchat.design.component.LinkPalette;
import dev.rtmkrptn.modernchat.design.component.Opacity;
import dev.rtmkrptn.modernchat.design.component.Panel;
import dev.rtmkrptn.modernchat.element.Message;
import dev.rtmkrptn.modernchat.element.SurfaceBox;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.util.ARGB;

import static dev.rtmkrptn.modernchat.design.classic.ClassicTokens.*;
import static dev.rtmkrptn.modernchat.design.token.DesignTokens.*;

/** Classic: vanilla's chat. Messages keep their text and lines; behind each, vanilla's black strip. */
public final class ClassicSystem extends DesignSystem {
    public ClassicSystem() {
        super(Look.CLASSIC, TABLE, ANIMATIONS);
    }

    @Override
    public boolean restyles() {
        return false;
    }

    @Override
    protected void surface(ChatComponent.ChatGraphicsAccess access, Message message, SurfaceBox box) {
        int a = Opacity.toByte(Math.clamp(box.alpha() * number(SURFACE_OPACITY), 0, 1));
        if (a == 0) return;
        access.fill(px(STRIP_LEFT), box.top(), box.chatWidth() + px(STRIP_PAST_CHAT), box.bottom(),
                ARGB.color(a, px(SURFACE)));
    }

    @Override
    public LinkPalette linkPalette(boolean own) {
        return LINK;
    }

    @Override
    public int drawPreviewPanel(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1) {
        Panel.tooltip(g, x0, y0, x1, y1);
        return PREVIEW_HOST;
    }

    @Override
    public void drawCardPreviewBackdrop(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1) {
        Panel.tooltip(g, x0, y0, x1, y1);
    }
}
