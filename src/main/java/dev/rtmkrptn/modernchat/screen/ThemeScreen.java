package dev.rtmkrptn.modernchat.screen;

import dev.rtmkrptn.modernchat.Lang;
import dev.rtmkrptn.modernchat.chat.ChatMessages;
import dev.rtmkrptn.modernchat.chat.MessageLife;
import dev.rtmkrptn.modernchat.config.ModernChatConfig;
import dev.rtmkrptn.modernchat.design.Design;
import dev.rtmkrptn.modernchat.design.Look;
import dev.rtmkrptn.modernchat.design.theme.Corners;
import dev.rtmkrptn.modernchat.design.theme.Theme;
import dev.rtmkrptn.modernchat.design.theme.Themes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Appearance: the current style's theme, every value it has, in one scrolling column. In a world
 * the column keeps to the right and the chat on the left is a live preview: every message in
 * chat shows while this screen is open. Saved to {@code config/modernchat/themes/<style>.json} on leaving.
 */
public class ThemeScreen extends Screen {
    private static final int COLUMN = 210;
    private static final int ROW = 24;
    private static final int TOP = 32;
    private static final int BOTTOM = 34;

    private final Screen parent;
    /** The column, top to bottom: a header (text) or a widget. */
    private final List<Object> rows = new ArrayList<>();
    private Button done;
    private int columnX;
    private double scroll;

    public ThemeScreen(Screen parent) {
        super(Lang.c("theme.title"));
        this.parent = parent;
    }

    private static Look look() {
        return Design.current().look();
    }

    private static Theme theme() {
        return Themes.of(look());
    }

    @Override
    protected void init() {
        MessageLife.preview(true);
        rows.clear();
        columnX = previewing() ? width - COLUMN - 12 : (width - COLUMN) / 2;
        Look look = look();
        Theme t = theme();
        rows.add(Button.builder(styleLabel(), b -> {
                    Themes.save(look());
                    ModernChatConfig.get().chatStyle = look().next().name().toLowerCase(Locale.ROOT);
                    ModernChatConfig.save();
                    ChatMessages.restyleAll();
                    rebuildWidgets();
                })
                .size(COLUMN, 20)
                .tooltip(Tooltip.create(Lang.c("settings.style.tip")))
                .build());

        rows.add(Lang.c("theme.section.colors"));
        color(look, Theme.Part.SURFACE, "theme.surface", () -> t.surface, v -> t.surface = v);
        color(look, Theme.Part.OWN_SURFACE, "theme.own_surface", () -> t.ownSurface, v -> t.ownSurface = v);
        color(look, Theme.Part.SERVICE, "theme.service", () -> t.serviceSurface, v -> t.serviceSurface = v);
        color(look, Theme.Part.ACCENT, "theme.accent", () -> t.accent, v -> t.accent = v);
        color(look, Theme.Part.DIVIDER, "theme.divider", () -> t.divider, v -> t.divider = v);
        color(look, Theme.Part.DIVIDER, "theme.own_divider", () -> t.ownDivider, v -> t.ownDivider = v);
        color(look, Theme.Part.TIME, "theme.time", () -> t.time, v -> t.time = v);
        color(look, Theme.Part.TIME, "theme.own_time", () -> t.ownTime, v -> t.ownTime = v);

        rows.add(Lang.c("theme.section.opacity"));
        rows.add(slider("theme.opacity", 0, 1, 0.01, () -> t.opacity, v -> t.opacity = (float) v, ThemeScreen::percent));
        rows.add(slider("theme.text_opacity", 0.1, 1, 0.01, () -> t.textOpacity, v -> t.textOpacity = (float) v, ThemeScreen::percent));

        rows.add(Lang.c("theme.section.size"));
        rows.add(slider("theme.text_size", 0.25, 1, 0.01, () -> t.textSize, v -> t.textSize = (float) v, ThemeScreen::percent));
        rows.add(slider("theme.width", 40, 320, 1, () -> t.width, v -> t.width = (int) v, ThemeScreen::px));
        rows.add(slider("theme.height_open", 20, 180, 1, () -> t.heightOpen, v -> t.heightOpen = (int) v, ThemeScreen::px));
        rows.add(slider("theme.height_closed", 20, 180, 1, () -> t.heightClosed, v -> t.heightClosed = (int) v, ThemeScreen::px));
        if (Theme.has(look, Theme.Part.LINE_SPACING)) {
            rows.add(slider("theme.line_spacing", 0, 1, 0.01, () -> t.lineSpacing, v -> t.lineSpacing = (float) v, ThemeScreen::percent));
        }

        if (Theme.has(look, Theme.Part.CARD_SPACING)) {
            rows.add(Lang.c("theme.section.spacing"));
            rows.add(slider("theme.pad_x", 0, 16, 1, () -> t.padX, v -> t.padX = (int) v, ThemeScreen::px));
            rows.add(slider("theme.pad_y", 0, 8, 1, () -> t.padY, v -> t.padY = (int) v, ThemeScreen::px));
            rows.add(slider("theme.gap_joined", 0, 16, 1, () -> t.gapJoined, v -> t.gapJoined = (int) v, ThemeScreen::px));
            rows.add(slider("theme.gap_separate", 0, 24, 1, () -> t.gapSeparate, v -> t.gapSeparate = (int) v, ThemeScreen::px));
            rows.add(slider("theme.roundness", 0, Corners.MAX, 1, () -> t.roundness, v -> t.roundness = (int) v,
                    v -> String.valueOf((int) Math.round(v))));
        }

        rows.add(Lang.c("theme.section.motion"));
        rows.add(slider("theme.speed", 0.25, 3, 0.05, () -> t.speed, v -> t.speed = (float) v,
                v -> String.format(Locale.ROOT, "%.2f×", v)));
        if (Theme.has(look, Theme.Part.BOUNCE)) {
            rows.add(slider("theme.bounce", 0, 1, 0.01, () -> t.bounce, v -> t.bounce = (float) v, ThemeScreen::percent));
        }

        rows.add(Component.empty());
        rows.add(Button.builder(Lang.c("theme.reset"), b -> {
                    Themes.reset(look());
                    rebuildWidgets();
                })
                .size(COLUMN, 20)
                .tooltip(Tooltip.create(Lang.c("theme.reset.tip", "config/modernchat/themes/"
                        + look.name().toLowerCase(Locale.ROOT) + ".json")))
                .build());

        for (Object row : rows) if (row instanceof AbstractWidget w) addRenderableWidget(w);
        done = addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose())
                .bounds(columnX, height - BOTTOM + 7, COLUMN, 20).build());
        place();
    }

    private int contentHeight() {
        int h = 0;
        for (Object row : rows) h += row instanceof Component ? 16 : ROW;
        return h;
    }

    private int maxScroll() {
        return Math.max(0, contentHeight() - (height - TOP - BOTTOM));
    }

    /** Puts every row where the scroll has it; rows not wholly in view are hidden. */
    private void place() {
        scroll = Math.clamp(scroll, 0, maxScroll());
        int y = TOP - (int) Math.round(scroll);
        for (Object row : rows) {
            if (row instanceof AbstractWidget w) {
                w.setPosition(columnX, y + 2);
                dev.rtmkrptn.modernchat.compat.Mc.setVisible(w, y + 2 >= TOP && y + 2 + w.getHeight() <= height - BOTTOM);
                y += ROW;
            } else {
                y += 16;
            }
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (super.mouseScrolled(mouseX, mouseY, scrollX, scrollY)) return true;
        scroll -= scrollY * ROW;
        place();
        return true;
    }

    @Override
    //#if MC>=26.4
    //$$ public void extractRenderState(GuiGraphicsExtractor g) {
    //#else
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
    //#endif
        //#if MC>=26.4
        //$$ super.extractRenderState(g);
        //#else
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        //#endif
        g.text(font, title.getString(), columnX + (COLUMN - font.width(title)) / 2, 12, 0xFFFFFFFF, true);
        int y = TOP - (int) Math.round(scroll);
        for (Object row : rows) {
            if (row instanceof Component header) {
                if (y + 4 >= TOP && y + 13 <= height - BOTTOM) {
                    g.text(font, header.getString(), columnX + 2, y + 5, 0xFFFFD866, true);
                }
                y += 16;
            } else {
                y += ROW;
            }
        }
        int max = maxScroll();
        if (max > 0) {
            // A slim scroll bar at the column's right.
            int x = columnX + COLUMN + 4;
            int track = height - TOP - BOTTOM;
            int thumb = Math.max(16, track * track / (track + max));
            int ty = TOP + (int) ((track - thumb) * (scroll / max));
            g.fill(x, TOP, x + 2, TOP + track, 0x40FFFFFF);
            g.fill(x, ty, x + 2, ty + thumb, 0xC0FFFFFF);
        }
    }

    @Override
    public void onClose() {
        dev.rtmkrptn.modernchat.compat.Mc.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static Component styleLabel() {
        return Lang.c("settings.value", Lang.c("settings.style"), ChatMessages.lookLabel());
    }

    private static String percent(double v) {
        return Math.round(v * 100) + "%";
    }

    private static String px(double v) {
        return Math.round(v) + " px";
    }

    /** A theme value changed: lay the chat out again (saved on leaving). */
    private static void changed() {
        Themes.touch(look());
    }

    // ---- colours ----

    private void color(Look look, Theme.Part part, String key, Supplier<String> get, Consumer<String> set) {
        if (Theme.has(look, part)) rows.add(new ColorField(font, Lang.c(key), get, set));
    }

    /** A colour: its name, its hex code to edit, and a swatch. */
    private static final class ColorField extends EditBox {
        private final Component label;
        private final Supplier<String> get;
        private final int labelWidth;

        ColorField(Font font, Component label, Supplier<String> get, Consumer<String> set) {
            super(font, 0, 0, COLUMN, 20, label);
            this.label = label;
            this.get = get;
            this.labelWidth = Math.min(COLUMN - 80, font.width(label) + 6);
            setMaxLength(7);
            setValue(get.get());
            setResponder(text -> {
                Integer rgb = Theme.parse(text);
                if (rgb == null) {
                    setTextColor(0xFFFF6B6B);
                    return;
                }
                setTextColor(0xFFE0E0E0);
                set.accept(Theme.hex(rgb));
                changed();
            });
            setTooltip(Tooltip.create(Lang.c("theme.color.tip")));
        }

        @Override
        //#if MC>=26.4
        //$$ public void extractWidgetRenderState(GuiGraphicsExtractor g) {
        //#else
        public void extractWidgetRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        //#endif
            // The label left of the box, the swatch inside its right end.
            int x = getX();
            int w = getWidth();
            Font font = Minecraft.getInstance().font;
            g.text(font, label, x, getY() + (getHeight() - 8) / 2, 0xFFFFFFFF, true);
            setX(x + labelWidth);
            setWidth(w - labelWidth);
            //#if MC>=26.4
            //$$ super.extractWidgetRenderState(g);
            //#else
            super.extractWidgetRenderState(g, mouseX, mouseY, partialTick);
            //#endif
            Integer rgb = Theme.parse(get.get());
            int sx1 = getX() + getWidth() - 3;
            int sx0 = sx1 - 14;
            g.fill(sx0 - 1, getY() + 3, sx1 + 1, getY() + getHeight() - 3, 0xFF000000);
            g.fill(sx0, getY() + 4, sx1, getY() + getHeight() - 4, 0xFF000000 | (rgb == null ? 0 : rgb));
            setX(x);
            setWidth(w);
        }
    }

    // ---- numbers ----

    private static AbstractSliderButton slider(String key, double min, double max, double step,
                                               Supplier<Number> get, java.util.function.DoubleConsumer set, Function<Double, String> format) {
        return new ThemeSlider(Lang.c(key), min, max, step, get, set, format);
    }

    private static final class ThemeSlider extends AbstractSliderButton {
        private final Component label;
        private final double min, max, step;
        private final java.util.function.DoubleConsumer set;
        private final Function<Double, String> format;

        ThemeSlider(Component label, double min, double max, double step, Supplier<Number> get, java.util.function.DoubleConsumer set,
                    Function<Double, String> format) {
            super(0, 0, COLUMN, 20, Component.empty(), (Math.clamp(get.get().doubleValue(), min, max) - min) / (max - min));
            this.label = label;
            this.min = min;
            this.max = max;
            this.step = step;
            this.set = set;
            this.format = format;
            updateMessage();
        }

        private double current() {
            double v = min + value * (max - min);
            return Math.clamp(Math.round(v / step) * step, min, max);
        }

        @Override
        protected void updateMessage() {
            setMessage(Component.empty().append(label).append(": " + format.apply(current())));
        }

        @Override
        protected void applyValue() {
            set.accept(current());
            changed();
        }
    }

    // ---- preview ----

    /** In a world: the column keeps to the right, and the chat on the left is the preview. */
    private boolean previewing() {
        return Minecraft.getInstance().level != null;
    }

    @Override
    //#if MC>=26.4
    //$$ public void extractBackground(GuiGraphicsExtractor g) {
    //#else
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
    //#endif
        if (!previewing()) {
            //#if MC>=26.4
            //$$ super.extractBackground(g);
            //#else
            super.extractBackground(g, mouseX, mouseY, partialTick);
            //#endif
            return;
        }
        // No blur: the chat is the preview. Darken only behind the column.
        int x = columnX - 12;
        for (int i = 0; i < 24; i++) g.fill(x - 24 + i, 0, x - 23 + i, height, (i * 0xA0 / 24) << 24);
        g.fill(x, 0, width, height, 0xA0000000);
    }

    @Override
    public void removed() {
        MessageLife.preview(false);
        Themes.save(look());
        super.removed();
    }
}
