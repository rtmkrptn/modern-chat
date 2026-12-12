package dev.rtmkrptn.modernchat.screen;

import dev.rtmkrptn.modernchat.design.Design;

import dev.rtmkrptn.modernchat.ModernChatClient;
import dev.rtmkrptn.modernchat.clipboard.ClipboardHistory;
import dev.rtmkrptn.modernchat.chat.ChatMessages;
import dev.rtmkrptn.modernchat.config.ModernChatConfig;
import dev.rtmkrptn.modernchat.media.MediaRegistry;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;
import java.util.function.Predicate;

/** Toggles for the settings people actually change. Everything else stays in config/modernchat.json. */
public class SettingsScreen extends Screen {
    private final Runnable back;

    public SettingsScreen(Runnable back) {
        super(dev.rtmkrptn.modernchat.Lang.c("settings.title"));
        this.back = back;
    }

    /** The settings tabs; the screen opens on the one used last. */
    private enum Tab {
        CHAT("settings.tab.chat"), MEDIA("settings.tab.media"), CLIPBOARD("settings.tab.clipboard");

        final String label;

        Tab(String label) {
            this.label = label;
        }
    }

    private static Tab lastTab = Tab.CHAT;
    private record Header(int x, int y, String text) {
    }

    private final java.util.List<Header> headers = new java.util.ArrayList<>();
    private int tabsX;
    private int tabsY;

    private static final int TAB_W = 110;
    private static final int ROW = 24;

    private static final int HEADER_H = 13;

    @Override
    protected void init() {
        headers.clear();
        Tab[] tabs = Tab.values();
        tabsX = this.width / 2 - tabs.length * (TAB_W + 2) / 2;
        tabsY = 30;
        for (int i = 0; i < tabs.length; i++) {
            Tab tab = tabs[i];
            addRenderableWidget(Button.builder(dev.rtmkrptn.modernchat.Lang.c(tab.label), b -> {
                if (lastTab != tab) {
                    lastTab = tab;
                    rebuildWidgets();
                }
            }).bounds(tabsX + i * (TAB_W + 2), tabsY, TAB_W, 20).build());
        }

        int x = this.width / 2 - 205;
        int y = tabsY + 20 + 8;
        switch (lastTab) {
            case CHAT -> {
                y = header(x, y, "settings.section.look");
                // Style and its theme (colours, opacity, size, spacing, motion) on their own screen.
                addRenderableWidget(Button.builder(appearanceLabel(), b -> dev.rtmkrptn.modernchat.compat.Mc.setScreen(new ThemeScreen(this)))
                        .bounds(x, y, 200, 20)
                        .tooltip(Tooltip.create(dev.rtmkrptn.modernchat.Lang.c("theme.open.tip")))
                        .build());
                addRenderableWidget(groupWindowButton(x + 210, y));
                y += ROW;
                toggle(x, y, "settings.smooth", c -> c.smoothScroll, c -> c.smoothScroll = !c.smoothScroll);
                addRenderableWidget(Button.builder(antiSpamLabel(), b -> {
                            ModernChatConfig c = ModernChatConfig.get();
                            c.antiSpamRepeats = nextStep(SPAM_STEPS, c.antiSpamRepeats);
                            ModernChatConfig.save();
                            b.setMessage(antiSpamLabel());
                        })
                        .bounds(x + 210, y, 200, 20)
                        .tooltip(Tooltip.create(dev.rtmkrptn.modernchat.Lang.c("settings.antispam.tip")))
                        .build());
                y += ROW;
                toggle(x, y, "settings.anti_junk", c -> c.antiJunk, c -> {
                    c.antiJunk = !c.antiJunk;
                    ChatMessages.restyleAll(); // every message, old ones too
                });
                y += ROW;

                y = header(x, y, "settings.section.closed");
                toggle(x, y, "settings.fade_group", c -> c.fadeByGroup, c -> c.fadeByGroup = !c.fadeByGroup);
                addRenderableWidget(Button.builder(keepLabel(), b -> {
                            ModernChatConfig c = ModernChatConfig.get();
                            c.keepLastMessages = nextStep(KEEP_STEPS, c.keepLastMessages);
                            ModernChatConfig.save();
                            b.setMessage(keepLabel());
                        })
                        .bounds(x + 210, y, 200, 20)
                        .tooltip(Tooltip.create(dev.rtmkrptn.modernchat.Lang.c("settings.keep.tip")))
                        .build());
                y += ROW;
                toggle(x, y, "settings.keep_media", c -> c.keepMediaMessages, c -> c.keepMediaMessages = !c.keepMediaMessages);
                toggle(x + 210, y, "settings.keep_system", c -> c.keepSystemMessages, c -> c.keepSystemMessages = !c.keepSystemMessages);
            }
            case MEDIA -> {
                y = header(x, y, "settings.section.pictures");
                addRenderableWidget(Button.builder(mediaModeLabel(), b -> {
                            ModernChatConfig c = ModernChatConfig.get();
                            int i = java.util.Arrays.asList(MEDIA_MODES).indexOf(c.mediaMode);
                            c.mediaMode = MEDIA_MODES[(i + 1) % MEDIA_MODES.length];
                            ModernChatConfig.save();
                            dev.rtmkrptn.modernchat.media.MediaLinks.onModeChanged();
                            b.setMessage(mediaModeLabel());
                        })
                        .bounds(x, y, 200, 20)
                        .tooltip(Tooltip.create(dev.rtmkrptn.modernchat.Lang.c("settings.media_mode.tip")))
                        .build());
                addRenderableWidget(Button.builder(webModeLabel(), b -> {
                            ModernChatConfig c = ModernChatConfig.get();
                            int i = java.util.Arrays.asList(WEB_MODES).indexOf(c.webPreviewMode);
                            c.webPreviewMode = WEB_MODES[(i + 1) % WEB_MODES.length];
                            ModernChatConfig.save();
                            dev.rtmkrptn.modernchat.media.MediaLinks.onModeChanged();
                            b.setMessage(webModeLabel());
                        })
                        .bounds(x + 210, y, 200, 20)
                        .tooltip(Tooltip.create(dev.rtmkrptn.modernchat.Lang.c("settings.web_mode.tip")))
                        .build());
                y += ROW;
                addRenderableWidget(Button.builder(qualityLabel(), b -> {
                            ModernChatConfig c = ModernChatConfig.get();
                            int i = java.util.Arrays.asList(QUALITY).indexOf(c.mediaQuality);
                            c.mediaQuality = QUALITY[(i + 1) % QUALITY.length];
                            ModernChatConfig.save();
                            MediaRegistry.reloadAll();
                            b.setMessage(qualityLabel());
                        })
                        .bounds(x + 210, y, 200, 20)
                        .tooltip(Tooltip.create(dev.rtmkrptn.modernchat.Lang.c("settings.quality.tip")))
                        .build());
                addRenderableWidget(Button.builder(dev.rtmkrptn.modernchat.Lang.c("settings.unload"), b -> MediaRegistry.clear())
                        .bounds(x, y, 200, 20)
                        .tooltip(Tooltip.create(dev.rtmkrptn.modernchat.Lang.c("settings.unload.tip")))
                        .build());
                y += ROW;

                y = header(x, y, "settings.section.emoji");
                toggle(x, y, "settings.color_emoji", c -> c.colorEmoji, c -> {
                    c.colorEmoji = !c.colorEmoji;
                    dev.rtmkrptn.modernchat.ModernChatClient.refreshChatLayout(); // every message, not just new ones
                });
                toggle(x + 210, y, "settings.expand_codes", c -> c.expandEmojiInOutgoingChat,
                        c -> c.expandEmojiInOutgoingChat = !c.expandEmojiInOutgoingChat);
                y += ROW;

                y = header(x, y, "settings.section.gifs");
                Button giphy = addRenderableWidget(Button.builder(giphyLabel(), b -> {
                            ModernChatConfig.get().giphyApiKey = "";
                            ModernChatConfig.save();
                            b.setMessage(giphyLabel());
                            b.active = false;
                        })
                        .bounds(x, y, 200, 20)
                        .tooltip(Tooltip.create(dev.rtmkrptn.modernchat.Lang.c("settings.giphy.tip")))
                        .build());
                giphy.active = !ModernChatConfig.get().giphyApiKey.isBlank();
            }
            case CLIPBOARD -> {
                y = header(x, y, "settings.section.history");
                toggle(x, y, "settings.save_history", c -> c.clipboardPersist, c -> c.clipboardPersist = !c.clipboardPersist);
                toggle(x + 210, y, "settings.external", c -> c.clipboardCaptureExternalCopies,
                        c -> c.clipboardCaptureExternalCopies = !c.clipboardCaptureExternalCopies);
                y += ROW;
                addRenderableWidget(Button.builder(dev.rtmkrptn.modernchat.Lang.c("settings.clear_history"), b -> ClipboardHistory.clear())
                        .bounds(x, y, 200, 20).build());
            }
        }

        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose())
                .bounds(this.width / 2 - 100, this.height - 28, 200, 20).build());
    }

    /** Adds a section title at {@code y}; returns where the section's first row goes. */
    private int header(int x, int y, String text) {
        headers.add(new Header(x, y, dev.rtmkrptn.modernchat.Lang.t(text)));
        return y + HEADER_H;
    }

    /** The next value after {@code current} in {@code steps}, wrapping round after the last. */
    /** The step after {@code current}, in the order listed, wrapping round after the last. */
    private static int nextStep(int[] steps, int current) {
        for (int i = 0; i < steps.length; i++) {
            if (steps[i] == current) return steps[(i + 1) % steps.length];
        }
        for (int step : steps) {
            if (step > current) return step;
        }
        return steps[0];
    }

    /** An ON/OFF button; {@code label} is a translation key, and {@code label.tip} its tooltip. */
    private void toggle(int x, int y, String label, Predicate<ModernChatConfig> get, Consumer<ModernChatConfig> flip) {
        Button button = Button.builder(label(label, get.test(ModernChatConfig.get())), b -> {
            flip.accept(ModernChatConfig.get());
            ModernChatConfig.save();
            b.setMessage(label(label, get.test(ModernChatConfig.get())));
        }).bounds(x, y, 200, 20).tooltip(Tooltip.create(dev.rtmkrptn.modernchat.Lang.c(label + ".tip"))).build();
        addRenderableWidget(button);
    }

    /** Values the "group messages" button steps through, in seconds; 0 is off. */
    private static final int[] GROUP_STEPS = {0, 5, 10, 30, 60, 120, 300};

    /** Clicking moves to the next value, wrapping round after the last. */
    private Button groupWindowButton(int x, int y) {
        return Button.builder(groupLabel(), b -> {
            ModernChatConfig config = ModernChatConfig.get();
            config.groupWindowSeconds = nextStep(GROUP_STEPS, config.groupWindowSeconds);
            ModernChatConfig.save();
            b.setMessage(groupLabel());
            // Messages already in chat regroup too: off splits every run, each with its own time.
            ChatMessages.restyleAll();
        }).bounds(x, y, 200, 20).tooltip(Tooltip.create(dev.rtmkrptn.modernchat.Lang.c("settings.group.tip"))).build();
    }

    private static final int[] KEEP_STEPS = {0, ModernChatConfig.KEEP_LAST_GROUP, 1, 3, 5, 10, 20};
    private static final int[] SPAM_STEPS = {0, 1, 2, 3, 5, 10};

    private static Component antiSpamLabel() {
        int n = ModernChatConfig.get().antiSpamRepeats;
        Component value = n <= 0 ? CommonComponents.OPTION_OFF : dev.rtmkrptn.modernchat.Lang.c("settings.antispam.value", n);
        return dev.rtmkrptn.modernchat.Lang.c("settings.value", dev.rtmkrptn.modernchat.Lang.c("settings.antispam"), value);
    }

    private static Component keepLabel() {
        int n = ModernChatConfig.get().keepLastMessages;
        Component value = n == ModernChatConfig.KEEP_LAST_GROUP ? dev.rtmkrptn.modernchat.Lang.c("settings.keep.group")
                : n <= 0 ? CommonComponents.OPTION_OFF
                : dev.rtmkrptn.modernchat.Lang.c(n == 1 ? "settings.keep.one" : n < 5 ? "settings.keep.few" : "settings.keep.many", n);
        return dev.rtmkrptn.modernchat.Lang.c("settings.value", dev.rtmkrptn.modernchat.Lang.c("settings.keep"), value);
    }

    private static final String[] QUALITY = {"low", "normal", "high", "best"};

    private static final String[] MEDIA_MODES = {"inline", "hover", "link"};
    private static final String[] WEB_MODES = {"inline", "hover", "off"};

    private static Component webModeLabel() {
        return dev.rtmkrptn.modernchat.Lang.c("settings.value", dev.rtmkrptn.modernchat.Lang.c("settings.web_mode"),
                dev.rtmkrptn.modernchat.Lang.c("settings.web_mode." + ModernChatConfig.get().webPreviewMode));
    }

    private static Component mediaModeLabel() {
        return dev.rtmkrptn.modernchat.Lang.c("settings.value", dev.rtmkrptn.modernchat.Lang.c("settings.media_mode"),
                dev.rtmkrptn.modernchat.Lang.c("settings.media_mode." + ModernChatConfig.get().mediaMode));
    }

    private static Component qualityLabel() {
        String q = ModernChatConfig.get().mediaQuality;
        return dev.rtmkrptn.modernchat.Lang.c("settings.value", dev.rtmkrptn.modernchat.Lang.c("settings.quality"), dev.rtmkrptn.modernchat.Lang.c("settings.quality." + (q == null ? "normal" : q)));
    }

    private static Component appearanceLabel() {
        return dev.rtmkrptn.modernchat.Lang.c("settings.appearance", ChatMessages.lookLabel());
    }

    private static Component styleLabel() {
        return dev.rtmkrptn.modernchat.Lang.c("settings.value", dev.rtmkrptn.modernchat.Lang.c("settings.style"), ChatMessages.lookLabel());
    }

    private static Component groupLabel() {
        int s = ModernChatConfig.get().groupWindowSeconds;
        Component value = s <= 0 ? CommonComponents.OPTION_OFF
                : s < 60 || s % 60 != 0 ? dev.rtmkrptn.modernchat.Lang.c("unit.seconds", s) : dev.rtmkrptn.modernchat.Lang.c("unit.minutes", s / 60);
        return dev.rtmkrptn.modernchat.Lang.c("settings.value", dev.rtmkrptn.modernchat.Lang.c("settings.group"), value);
    }

    private static Component label(String label, boolean on) {
        return dev.rtmkrptn.modernchat.Lang.c("settings.value", dev.rtmkrptn.modernchat.Lang.c(label), on ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF);
    }

    @Override
    //#if MC>=26.4
    //$$ public void extractRenderState(GuiGraphicsExtractor graphics) {
    //#else
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
    //#endif
        //#if MC>=26.4
        //$$ super.extractRenderState(graphics);
        //#else
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        //#endif
        graphics.text(this.font, this.title.getString(), (this.width - this.font.width(this.title)) / 2, 14, 0xFFFFFFFF, true);
        // The open tab: highlighted text and a bar under its button.
        int i = lastTab.ordinal();
        int tx = tabsX + i * (TAB_W + 2);
        graphics.fill(tx + 4, tabsY + 21, tx + TAB_W - 4, tabsY + 23, 0xFFFFFFFF);
        for (Header h : headers) {
            graphics.text(this.font, h.text(), h.x() + 2, h.y(), 0xFFFFD866, true);
            int lineX = h.x() + 2 + this.font.width(h.text()) + 6;
            graphics.fill(lineX, h.y() + 4, h.x() + 410, h.y() + 5, 0x66FFFFFF);
        }
    }

    private static Component giphyLabel() {
        return dev.rtmkrptn.modernchat.Lang.c(ModernChatConfig.get().giphyApiKey.isBlank() ? "settings.giphy.unset" : "settings.giphy.set");
    }

    @Override
    public void onClose() {
        back.run();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
