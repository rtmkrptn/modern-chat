package dev.rtmkrptn.modernchat.design.classic;

import dev.rtmkrptn.modernchat.design.DesignSystem;
import dev.rtmkrptn.modernchat.design.Look;
import dev.rtmkrptn.modernchat.design.MessagePose;
import dev.rtmkrptn.modernchat.design.component.LinkPalette;
import dev.rtmkrptn.modernchat.design.component.Panel;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.util.ARGB;

import static dev.rtmkrptn.modernchat.design.classic.ClassicTokens.*;

/** Classic: vanilla's chat. Messages keep their text and lines; behind each, vanilla's black strip. */
public final class ClassicSystem extends DesignSystem {
    public ClassicSystem() {
        super(Look.CLASSIC, MOTION);
    }

    @Override
    public boolean restyles() {
        return false;
    }

    @Override
    protected void drawSurface(ChatComponent.ChatGraphicsAccess access, int top, int bottom, int chatWidth,
                               float backgroundOpacity, GuiMessage.Line line, boolean first, boolean last,
                               int fallbackWidth, float alpha) {
        dev.rtmkrptn.modernchat.design.theme.Theme t = dev.rtmkrptn.modernchat.design.theme.Themes.of(Look.CLASSIC);
        int a = Math.round(Math.clamp(alpha * t.opacity, 0, 1) * 255);
        if (a == 0) return;
        access.fill(STRIP_LEFT, top, chatWidth + STRIP_RIGHT_EXTRA, bottom,
                ARGB.color(a, t.rgb(dev.rtmkrptn.modernchat.design.theme.Theme.Color.SURFACE)));
    }

    /** A new line rises a few pixels into place as it fades in. */
    @Override
    public MessagePose messagePose(GuiMessage message, float enter, float leave) {
        if (enter >= 1) return MessagePose.REST;
        return new MessagePose(0, (1 - enter) * RISE, 1, Math.clamp(enter, 0, 1), 0);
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
