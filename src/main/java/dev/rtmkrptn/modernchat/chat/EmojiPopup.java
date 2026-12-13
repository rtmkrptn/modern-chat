package dev.rtmkrptn.modernchat.chat;

import dev.rtmkrptn.modernchat.design.Space;

import com.mojang.blaze3d.platform.InputConstants;
import dev.rtmkrptn.modernchat.config.ModernChatConfig;
import dev.rtmkrptn.modernchat.emoji.ColorEmoji;
import dev.rtmkrptn.modernchat.emoji.EmojiRegistry;
import dev.rtmkrptn.modernchat.emoji.EmojiTextures;
import dev.rtmkrptn.modernchat.media.MediaRef;
import dev.rtmkrptn.modernchat.media.MediaRegistry;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * The emoji and GIF picker: a popup over the chat bar, after Telegram's. Emoji / GIFs switch at
 * the top, then a search field; the emoji page has a scrolling grid grouped by category (recent
 * ones first) and category tabs along the bottom, the GIF page a two-column grid of trending or
 * found GIFs. Drawn and fed input by ChatScreenMixin while it is open.
 */
public final class EmojiPopup {
    public enum Mode { EMOJI, GIFS }

    private static final int COLS = 9;
    private static final int CELL = 18;
    private static final int PAD = 6;
    private static final int SWITCH_H = 14;
    private static final int SEARCH_H = 14;
    private static final int TAB_H = 16;
    private static final int HEADER_H = 12;
    private static final int GRID_W = COLS * CELL;
    private static final int GRID_H = 7 * CELL;
    public static final int WIDTH = PAD * 2 + GRID_W;
    public static final int HEIGHT = PAD + SWITCH_H + Space.M + SEARCH_H + Space.M + GRID_H + Space.M + TAB_H + PAD;
    /** Height of the picker that only picks emoji: it has no Emoji / GIFs switch. */
    public static final int EMOJI_ONLY_HEIGHT = HEIGHT - SWITCH_H - Space.M;
    private static final int RECENT_MAX = 18;
    private static final int GIF_GAP = 2;
    private static final int GIF_COL_W = (GRID_W - GIF_GAP) / 2;

    private static final int PANEL = dev.rtmkrptn.modernchat.design.Chrome.PANEL;
    private static final int BORDER = dev.rtmkrptn.modernchat.design.Chrome.BORDER;
    private static final int FIELD = dev.rtmkrptn.modernchat.design.Chrome.FIELD;
    private static final int FOCUS = dev.rtmkrptn.modernchat.design.Chrome.FOCUS;
    private static final int HOVER = dev.rtmkrptn.modernchat.design.Chrome.HOVER;
    private static final int MUTED = dev.rtmkrptn.modernchat.design.Chrome.MUTED;
    private static final int LINK = dev.rtmkrptn.modernchat.design.Chrome.LINK;

    private record Category(String title, String icon, List<String> groups) {
    }

    private static final List<Category> CATEGORIES = List.of(
            new Category("emoji.cat.people", "😀", List.of("Smileys & Emotion", "People & Body")),
            new Category("emoji.cat.nature", "🐶", List.of("Animals & Nature")),
            new Category("emoji.cat.food", "🍏", List.of("Food & Drink")),
            new Category("emoji.cat.activities", "⚽", List.of("Activities")),
            new Category("emoji.cat.travel", "🚗", List.of("Travel & Places")),
            new Category("emoji.cat.objects", "💡", List.of("Objects")),
            new Category("emoji.cat.symbols", "🔣", List.of("Symbols")),
            new Category("emoji.cat.flags", "🏁", List.of("Flags")));
    private static final String RECENT_ICON = "🕘";
    private static final String GIPHY_KEYS = "https://developers.giphy.com/dashboard/";
    /**
     * GIPHY's API terms ask for this mark wherever their GIFs are shown. Kept in English in every
     * language, as GIPHY writes it.
     */
    private static final String GIPHY_ATTRIBUTION = "Powered by GIPHY";
    /** The row under the GIF grid that holds the attribution. */
    private static final int ATTRIBUTION_H = 11;

    private record Section(String title, @Nullable String icon, List<ColorEmoji.Entry> items, int top, int height) {
    }

    private record Placed(GifSearch.Gif gif, int x, int y, int w, int h) {
    }

    private static @Nullable List<List<ColorEmoji.Entry>> byCategory;
    private static @Nullable EmojiPopup current;
    private static Mode lastMode = Mode.EMOJI;
    private static final GifSearch GIFS = new GifSearch();

    private final Font font;
    private final int x;
    private final int y;
    private final EditBox search;
    /** Called with the emoji picked; the popup stays open. */
    private final Consumer<ColorEmoji.Entry> onPick;
    private final Consumer<GifSearch.Gif> onGif;
    private Mode mode;
    /** Picks only emoji (a button's icon): no Emoji / GIFs switch, and the GIF page never opens. */
    private final boolean emojiOnly;
    private String emojiQuery;
    private boolean switching;
    private List<Section> sections = List.of();
    private final List<Placed> placed = new ArrayList<>();
    private int placedCount = -1;
    private int contentHeight;
    private double scrollTarget;
    private double scroll;
    private long lastNanos;

    public EmojiPopup(Font font, int x, int y, String query, Consumer<ColorEmoji.Entry> onPick,
                      Consumer<GifSearch.Gif> onGif) {
        this(font, x, y, query, onPick, onGif, false);
    }

    /** A picker of emoji alone, {@link #EMOJI_ONLY_HEIGHT} high. */
    public static EmojiPopup emojiOnly(Font font, int x, int y, Consumer<ColorEmoji.Entry> onPick) {
        return new EmojiPopup(font, x, y, "", onPick, gif -> {
        }, true);
    }

    private EmojiPopup(Font font, int x, int y, String query, Consumer<ColorEmoji.Entry> onPick,
                       Consumer<GifSearch.Gif> onGif, boolean emojiOnly) {
        this.emojiOnly = emojiOnly;
        this.mode = emojiOnly ? Mode.EMOJI : lastMode;
        this.font = font;
        this.x = x;
        this.y = y;
        this.onPick = onPick;
        this.onGif = onGif;
        this.emojiQuery = query;
        this.search = new EditBox(font, x + PAD + 15, searchTop() + 3, WIDTH - 2 * PAD - 19, 9, dev.rtmkrptn.modernchat.Lang.c("emoji.search"));
        search.setBordered(false);
        search.setMaxLength(64);
        switching = true;
        search.setValue(mode == Mode.EMOJI ? query : GIFS.query());
        switching = false;
        search.setResponder(this::queryChanged);
        search.setFocused(true);
        if (mode == Mode.GIFS) GIFS.setQuery(GIFS.query());
        rebuild();
        current = this;
    }

    /** The open picker, for tests. */
    public static @Nullable EmojiPopup current() {
        return current;
    }

    public void close() {
        if (current == this) current = null;
    }

    /** As if the first emoji in the grid were clicked; for tests. */
    public void pickFirstEmoji() {
        for (Section s : sections) {
            if (!s.items().isEmpty()) {
                pick(s.items().getFirst());
                return;
            }
        }
    }

    /** As if the GIF were clicked; for tests. */
    public void pickGif(GifSearch.Gif gif) {
        onGif.accept(gif);
    }

    public Mode mode() {
        return mode;
    }

    public String query() {
        return emojiQuery;
    }

    public boolean contains(double mx, double my) {
        return mx >= x && mx < x + WIDTH && my >= y && my < y + height();
    }

    public void setMode(Mode m) {
        if (m == mode || emojiOnly) return;
        mode = m;
        lastMode = m;
        switching = true;
        search.setValue(m == Mode.EMOJI ? emojiQuery : GIFS.query());
        switching = false;
        if (m == Mode.GIFS) GIFS.setQuery(GIFS.query());
        scrollTarget = 0;
        scroll = 0;
        rebuild();
    }

    private int searchTop() {
        return y + PAD + (emojiOnly ? 0 : SWITCH_H + Space.M);
    }

    private int height() {
        return emojiOnly ? EMOJI_ONLY_HEIGHT : HEIGHT;
    }

    private int gridTop() {
        return searchTop() + SEARCH_H + Space.M;
    }

    /** The grid's height: on the GIF page it also takes the row the category tabs use. */
    private int gridH() {
        return mode == Mode.GIFS ? GRID_H + Space.M + TAB_H - ATTRIBUTION_H : GRID_H;
    }

    private int bottomRowTop() {
        return y + height() - PAD - TAB_H;
    }

    private void queryChanged(String value) {
        if (switching) return;
        if (mode == Mode.EMOJI) {
            emojiQuery = value;
            rebuild();
        } else if (GifSearch.hasKey()) {
            GIFS.setQuery(value);
            scrollTarget = 0;
        } else if (value.trim().matches("[A-Za-z0-9]{20,64}")) {
            // A pasted GIPHY key: saved as soon as it lands, no Enter needed.
            ModernChatConfig.get().giphyApiKey = value.trim();
            ModernChatConfig.save();
            switching = true;
            search.setValue("");
            switching = false;
            GIFS.setQuery("");
            GIFS.retry();
        }
    }

    // ---- emoji content ------------------------------------------------------------------------

    private static List<List<ColorEmoji.Entry>> byCategory() {
        if (byCategory == null) {
            List<List<ColorEmoji.Entry>> lists = new ArrayList<>();
            for (Category c : CATEGORIES) {
                List<ColorEmoji.Entry> items = new ArrayList<>();
                for (ColorEmoji.Entry e : ColorEmoji.entries()) {
                    if (e.visible() && c.groups().contains(e.group())) items.add(e);
                }
                lists.add(items);
            }
            byCategory = lists;
        }
        return byCategory;
    }

    private void rebuild() {
        if (mode == Mode.GIFS) {
            placedCount = -1;
            return;
        }
        List<Section> out = new ArrayList<>();
        int top = 0;
        String q = emojiQuery.trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) {
            List<ColorEmoji.Entry> recent = new ArrayList<>();
            for (String text : ModernChatConfig.get().recentEmoji) {
                ColorEmoji.Entry e = ColorEmoji.find(text);
                if (e != null) recent.add(e);
            }
            if (!recent.isEmpty()) {
                Section s = section(dev.rtmkrptn.modernchat.Lang.t("emoji.recent"), RECENT_ICON, recent, top, true);
                out.add(s);
                top += s.height();
            }
            List<List<ColorEmoji.Entry>> lists = byCategory();
            for (int i = 0; i < CATEGORIES.size(); i++) {
                Section s = section(dev.rtmkrptn.modernchat.Lang.t(CATEGORIES.get(i).title()), CATEGORIES.get(i).icon(), lists.get(i), top, true);
                out.add(s);
                top += s.height();
            }
        } else {
            Set<ColorEmoji.Entry> found = new LinkedHashSet<>();
            // Shortcodes first (":fire"), then names containing every word.
            String code = q.replace(":", "").replace(' ', '_');
            for (Map.Entry<String, String> c : EmojiRegistry.all().entrySet()) {
                if (c.getKey().startsWith(code)) {
                    ColorEmoji.Entry e = ColorEmoji.find(c.getValue());
                    if (e != null) found.add(e);
                }
            }
            String[] words = q.split("\\s+");
            for (ColorEmoji.Entry e : ColorEmoji.entries()) {
                if (!e.visible()) continue;
                boolean all = true;
                for (String w : words) all &= e.name().contains(w);
                if (all) found.add(e);
            }
            Section s = section("", null, new ArrayList<>(found), 0, false);
            out.add(s);
            top = s.height();
        }
        sections = out;
        contentHeight = top;
        scrollTarget = 0;
        scroll = 0;
    }

    private static Section section(String title, @Nullable String icon, List<ColorEmoji.Entry> items, int top, boolean header) {
        int rows = (items.size() + COLS - 1) / COLS;
        return new Section(title, icon, items, top, (header ? HEADER_H : 0) + rows * CELL);
    }

    // ---- GIF content --------------------------------------------------------------------------

    /** Two-column masonry: each GIF goes under the shorter column, at its own aspect ratio. */
    private void layoutGifs() {
        List<GifSearch.Gif> gifs = GIFS.results();
        if (placedCount == gifs.size()) return;
        if (gifs.size() < placedCount || placedCount < 0) {
            scrollTarget = 0;
            scroll = 0;
        }
        placed.clear();
        int[] col = {0, 0};
        for (GifSearch.Gif gif : gifs) {
            int c = col[0] <= col[1] ? 0 : 1;
            int h = Math.clamp(Math.round(GIF_COL_W * (float) gif.height() / gif.width()), 24, 140);
            placed.add(new Placed(gif, c * (GIF_COL_W + GIF_GAP), col[c], GIF_COL_W, h));
            col[c] += h + GIF_GAP;
        }
        placedCount = gifs.size();
        contentHeight = Math.max(col[0], col[1]);
    }

    private int maxScroll() {
        return Math.max(0, contentHeight - gridH());
    }

    // ---- drawing ------------------------------------------------------------------------------

    public void render(GuiGraphicsExtractor g, int mx, int my, float partialTick) {
        EmojiTextures.uploadReady();
        if (mode == Mode.GIFS) {
            GIFS.tick();
            layoutGifs();
        }
        long now = System.nanoTime();
        double dt = lastNanos == 0 ? 0 : Math.min(0.1, (now - lastNanos) / 1e9);
        lastNanos = now;
        scrollTarget = Math.clamp(scrollTarget, 0, maxScroll());
        scroll += (scrollTarget - scroll) * dev.rtmkrptn.modernchat.design.motion.Motion.ease(dt, dev.rtmkrptn.modernchat.design.motion.Motion.POPUP_SCROLL);
        if (Math.abs(scrollTarget - scroll) < 0.3) scroll = scrollTarget;

        rounded(g, x, y, x + WIDTH, y + height(), BORDER);
        rounded(g, x + 1, y + 1, x + WIDTH - 1, y + height() - 1, PANEL);

        // Emoji / GIFs switch.
        int sx0 = x + PAD;
        int sy0 = y + PAD;
        int half = GRID_W / 2;
        if (!emojiOnly) rounded(g, sx0, sy0, sx0 + GRID_W, sy0 + SWITCH_H, FIELD);
        String[] labels = {dev.rtmkrptn.modernchat.Lang.t("emoji.tab.emoji"), dev.rtmkrptn.modernchat.Lang.t("emoji.tab.gifs")};
        for (int i = 0; i < (emojiOnly ? 0 : 2); i++) {
            int tx = sx0 + i * half;
            boolean active = mode.ordinal() == i;
            boolean hover = mx >= tx && mx < tx + half && my >= sy0 && my < sy0 + SWITCH_H;
            if (active) rounded(g, tx + 1, sy0 + 1, tx + half - 1, sy0 + SWITCH_H - 1, HOVER);
            else if (hover) rounded(g, tx + 1, sy0 + 1, tx + half - 1, sy0 + SWITCH_H - 1, dev.rtmkrptn.modernchat.design.Chrome.CARD);
            g.text(font, labels[i], tx + (half - font.width(labels[i])) / 2, sy0 + 3, active ? dev.rtmkrptn.modernchat.design.Chrome.TEXT : MUTED, false);
        }

        // Search field.
        int fx0 = x + PAD;
        int fy0 = searchTop();
        int fx1 = x + WIDTH - PAD;
        int fy1 = fy0 + SEARCH_H;
        rounded(g, fx0, fy0, fx1, fy1, FOCUS);
        rounded(g, fx0 + 1, fy0 + 1, fx1 - 1, fy1 - 1, FIELD);
        ColorEmoji.Entry glass = ColorEmoji.find("🔍");
        if (glass != null) g.text(font, glass.component(), fx0 + 4, fy0 + 3, dev.rtmkrptn.modernchat.design.Chrome.TEXT, false);
        dev.rtmkrptn.modernchat.compat.Mc.extractWidget(search, g, mx, my, partialTick);
        if (search.getValue().isEmpty()) {
            String hint = dev.rtmkrptn.modernchat.Lang.t(mode == Mode.EMOJI ? "emoji.search" : GifSearch.hasKey() ? "emoji.search_gifs" : "emoji.paste_key");
            g.text(font, hint, search.getX() + 1, search.getY(), MUTED, false);
        }

        int gx = x + PAD;
        int gy = gridTop();
        if (mode == Mode.EMOJI) {
            renderEmoji(g, mx, my, gx, gy);
        } else {
            renderGifs(g, mx, my, gx, gy);
            g.text(font, GIPHY_ATTRIBUTION, gx + (GRID_W - font.width(GIPHY_ATTRIBUTION)) / 2, y + height() - PAD - 8, MUTED, false);
        }

        // Slim scroll bar in the right padding.
        if (maxScroll() > 0) {
            float thumb = Math.max(10, gridH() * (float) gridH() / contentHeight);
            int ty = gy + Math.round((float) (scroll / maxScroll()) * (gridH() - thumb));
            g.fill(gx + GRID_W + 2, ty, gx + GRID_W + 4, ty + Math.round(thumb), dev.rtmkrptn.modernchat.design.Chrome.SCROLL_THUMB);
        }
    }

    private void renderEmoji(GuiGraphicsExtractor g, int mx, int my, int gx, int gy) {
        ColorEmoji.Entry hovered = null;
        boolean inGrid = mx >= gx && mx < gx + GRID_W && my >= gy && my < gy + gridH();
        g.enableScissor(gx, gy, gx + GRID_W, gy + gridH());
        int sc = (int) Math.round(scroll);
        for (Section s : sections) {
            int sTop = gy + s.top() - sc;
            // Rows up to one grid-height above and two below are made ahead, off the render
            // thread, so they are ready by the time they scroll in.
            int ahead = gridH() * 2;
            if (sTop > gy + gridH() + ahead || sTop + s.height() < gy - gridH()) continue;
            int itemsTop = sTop;
            if (!s.title().isEmpty()) {
                if (sTop < gy + gridH() && sTop + HEADER_H > gy) g.text(font, s.title(), gx + 2, sTop + 2, MUTED, false);
                itemsTop += HEADER_H;
            }
            for (int i = 0; i < s.items().size(); i++) {
                int cx = gx + (i % COLS) * CELL;
                int cy = itemsTop + (i / COLS) * CELL;
                ColorEmoji.Entry e = s.items().get(i);
                if (cy + CELL < gy || cy > gy + gridH()) {
                    if (cy < gy + gridH() + ahead && cy + CELL > gy - gridH()) EmojiTextures.prefetch(e, 16);
                    continue;
                }
                if (inGrid && mx >= cx && mx < cx + CELL && my >= cy && my < cy + CELL) {
                    hovered = e;
                    rounded(g, cx, cy, cx + CELL, cy + CELL, HOVER);
                }
                drawEmoji(g, e, cx + 1, cy + 1, 16);
            }
        }
        if (contentHeight == 0) centred(g, gx, gy, dev.rtmkrptn.modernchat.Lang.t("emoji.none"), MUTED);
        g.disableScissor();

        // Category tabs.
        int tabsY = bottomRowTop();
        List<Section> tabs = tabSections();
        int active = activeTab(tabs);
        int tabW = GRID_W / Math.max(1, tabs.size());
        for (int i = 0; i < tabs.size(); i++) {
            int tx = gx + i * tabW;
            boolean hover = mx >= tx && mx < tx + tabW && my >= tabsY && my < tabsY + TAB_H;
            if (i == active || hover) rounded(g, tx + 1, tabsY, tx + tabW - 1, tabsY + TAB_H, i == active ? HOVER : dev.rtmkrptn.modernchat.design.Chrome.TILE);
            ColorEmoji.Entry icon = ColorEmoji.find(tabs.get(i).icon());
            if (icon != null) drawEmoji(g, icon, tx + (tabW - 12) / 2, tabsY + 2, 12);
        }

        if (hovered != null) {
            String code = shortcodeFor(hovered);
            g.setTooltipForNextFrame(font, Component.literal(hovered.name() + (code != null ? "  :" + code + ":" : "")), mx, my);
        }
    }

    private void drawEmoji(GuiGraphicsExtractor g, ColorEmoji.Entry e, int x, int y, int size) {
        if (EmojiTextures.draw(g, e, x, y, size)) return;
        // Not loaded yet: the small font glyph, scaled up.
        float scale = size / 8f;
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        g.text(font, e.component(), 0, 0, dev.rtmkrptn.modernchat.design.Chrome.TEXT, false);
        g.pose().popMatrix();
    }

    private void renderGifs(GuiGraphicsExtractor g, int mx, int my, int gx, int gy) {
        if (!GifSearch.hasKey()) {
            String[] lines = {dev.rtmkrptn.modernchat.Lang.t("emoji.giphy.1"), dev.rtmkrptn.modernchat.Lang.t("emoji.giphy.2"), dev.rtmkrptn.modernchat.Lang.t("emoji.giphy.3"), dev.rtmkrptn.modernchat.Lang.t("emoji.giphy.4")};
            int ty = gy + 24;
            for (String line : lines) {
                g.text(font, line, gx + (GRID_W - font.width(line)) / 2, ty, dev.rtmkrptn.modernchat.design.Chrome.TEXT_DIM, false);
                ty += 11;
            }
            String link = "developers.giphy.com";
            int lx = gx + (GRID_W - font.width(link)) / 2;
            boolean hover = mx >= lx && mx < lx + font.width(link) && my >= ty + 6 && my < ty + 18;
            g.text(font, link, lx, ty + 7, hover ? dev.rtmkrptn.modernchat.design.Chrome.TEXT : LINK, false);
            g.fill(lx, ty + 16, lx + font.width(link), ty + 17, hover ? dev.rtmkrptn.modernchat.design.Chrome.TEXT : LINK);
            return;
        }

        GifSearch.Gif hovered = null;
        boolean inGrid = mx >= gx && mx < gx + GRID_W && my >= gy && my < gy + gridH();
        int sc = (int) Math.round(scroll);
        g.enableScissor(gx, gy, gx + GRID_W, gy + gridH());
        for (Placed p : placed) {
            int px = gx + p.x();
            int py = gy + p.y() - sc;
            if (py + p.h() < gy || py > gy + gridH()) continue;
            MediaRef ref = p.gif().preview();
            if (ref.state() == MediaRef.State.IDLE || ref.state() == MediaRef.State.EVICTED) MediaRegistry.requestLoad(ref);
            MediaRef.Frame frame = ref.currentFrame(64);
            if (frame == null) {
                g.fill(px, py, px + p.w(), py + p.h(), dev.rtmkrptn.modernchat.design.Chrome.TILE);
            } else {
                g.blit(dev.rtmkrptn.modernchat.compat.Mc.GUI_TEXTURED, frame.texture(), px, py, frame.u(), frame.v(), p.w(), p.h(),
                        frame.frameWidth(), frame.frameHeight(), frame.textureWidth(), frame.textureHeight());
            }
            if (inGrid && mx >= px && mx < px + p.w() && my >= py && my < py + p.h()) {
                hovered = p.gif();
                g.fill(px, py, px + p.w(), py + 1, FOCUS);
                g.fill(px, py + p.h() - 1, px + p.w(), py + p.h(), FOCUS);
                g.fill(px, py, px + 1, py + p.h(), FOCUS);
                g.fill(px + p.w() - 1, py, px + p.w(), py + p.h(), FOCUS);
            }
        }
        if (placed.isEmpty()) {
            String msg = GIFS.error() != null ? GIFS.error() : dev.rtmkrptn.modernchat.Lang.t(GIFS.loading() ? "emoji.loading" : "emoji.no_gifs");
            centred(g, gx, gy, msg, GIFS.error() != null ? dev.rtmkrptn.modernchat.design.Chrome.ERROR : MUTED);
        }
        g.disableScissor();
        if (scroll > maxScroll() - 60) GIFS.loadMore();
        if (hovered != null && !hovered.title().isBlank()) g.setTooltipForNextFrame(font, Component.literal(hovered.title()), mx, my);
    }

    private void centred(GuiGraphicsExtractor g, int gx, int gy, String text, int color) {
        g.text(font, text, gx + (GRID_W - font.width(text)) / 2, gy + gridH() / 2 - 4, color, false);
    }

    /** Tabs: every category, plus "Frequently Used" when there are recents. */
    private List<Section> tabSections() {
        if (!emojiQuery.isBlank()) {
            List<Section> plain = new ArrayList<>();
            if (!ModernChatConfig.get().recentEmoji.isEmpty()) plain.add(new Section(dev.rtmkrptn.modernchat.Lang.t("emoji.recent"), RECENT_ICON, List.of(), 0, 0));
            for (Category c : CATEGORIES) plain.add(new Section(dev.rtmkrptn.modernchat.Lang.t(c.title()), c.icon(), List.of(), 0, 0));
            return plain;
        }
        return sections;
    }

    private int activeTab(List<Section> tabs) {
        if (!emojiQuery.isBlank()) return -1;
        int active = 0;
        for (int i = 0; i < tabs.size(); i++) {
            if (tabs.get(i).top() <= scrollTarget + 1) active = i;
        }
        return active;
    }

    private static @Nullable String shortcodeFor(ColorEmoji.Entry e) {
        for (Map.Entry<String, String> code : EmojiRegistry.all().entrySet()) {
            if (code.getValue().equals(e.text()) || code.getValue().equals(e.text().replace("️", ""))) return code.getKey();
        }
        return null;
    }

    private static void rounded(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int color) {
        g.fill(x0 + 1, y0, x1 - 1, y1, color);
        g.fill(x0, y0 + 1, x0 + 1, y1 - 1, color);
        g.fill(x1 - 1, y0 + 1, x1, y1 - 1, color);
    }

    // ---- input --------------------------------------------------------------------------------

    /** Returns true when the click was on the popup (and is used up). */
    public boolean mouseClicked(double mx, double my, boolean shift) {
        if (!contains(mx, my)) return false;
        int gx = x + PAD;
        int sy0 = y + PAD;
        if (!emojiOnly && my >= sy0 && my < sy0 + SWITCH_H) {
            setMode(mx < gx + GRID_W / 2 ? Mode.EMOJI : Mode.GIFS);
            return true;
        }
        int gy = gridTop();
        boolean inGrid = mx >= gx && mx < gx + GRID_W && my >= gy && my < gy + gridH();
        if (mode == Mode.GIFS) {
            if (!GifSearch.hasKey()) {
                int linkY = gy + 24 + 4 * 11;
                if (inGrid && my >= linkY + 6 && my < linkY + 18) {
                    var mc = net.minecraft.client.Minecraft.getInstance();
                    if (dev.rtmkrptn.modernchat.compat.Mc.screen() != null) net.minecraft.client.gui.screens.ConfirmLinkScreen.confirmLinkNow(dev.rtmkrptn.modernchat.compat.Mc.screen(), URI.create(GIPHY_KEYS));
                }
                return true;
            }
            if (!inGrid) return true;
            int sc = (int) Math.round(scroll);
            for (Placed p : placed) {
                int px = gx + p.x();
                int py = gy + p.y() - sc;
                if (mx >= px && mx < px + p.w() && my >= py && my < py + p.h()) {
                    onGif.accept(p.gif());
                    return true;
                }
            }
            if (GIFS.error() != null) GIFS.retry();
            return true;
        }
        if (inGrid) {
            int sc = (int) Math.round(scroll);
            for (Section s : sections) {
                int itemsTop = gy + s.top() - sc + (s.title().isEmpty() ? 0 : HEADER_H);
                int row = (int) Math.floor((my - itemsTop) / CELL);
                int col = (int) ((mx - gx) / CELL);
                int i = row * COLS + col;
                if (my >= itemsTop && row >= 0 && col < COLS && i < s.items().size() && my < gy + s.top() - sc + s.height()) {
                    pick(s.items().get(i));
                    return true;
                }
            }
            return true;
        }
        int tabsY = bottomRowTop();
        if (my >= tabsY && my < tabsY + TAB_H) {
            List<Section> tabs = tabSections();
            int tabW = GRID_W / Math.max(1, tabs.size());
            int i = (int) ((mx - gx) / tabW);
            if (i >= 0 && i < tabs.size()) {
                String title = tabs.get(i).title();
                if (!emojiQuery.isEmpty()) search.setValue("");
                for (Section s : sections) {
                    if (s.title().equals(title)) scrollTarget = s.top();
                }
            }
        }
        return true;
    }

    public void mouseScrolled(double amount) {
        scrollTarget = Math.clamp(scrollTarget - amount * CELL * 2, 0, maxScroll());
    }

    /** Typing goes to the search field (Enter is the chat's: it sends). Returns false for Escape. */
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == InputConstants.KEY_ESCAPE) return false;
        if (event.key() == InputConstants.KEY_TAB) {
            setMode(mode == Mode.EMOJI ? Mode.GIFS : Mode.EMOJI);
            return true;
        }
        search.keyPressed(event);
        return true;
    }

    public void charTyped(CharacterEvent event) {
        search.charTyped(event);
    }

    private void pick(ColorEmoji.Entry e) {
        List<String> recent = ModernChatConfig.get().recentEmoji;
        recent.remove(e.text());
        recent.addFirst(e.text());
        while (recent.size() > RECENT_MAX) recent.removeLast();
        ModernChatConfig.save();
        onPick.accept(e);
    }
}
