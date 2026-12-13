package dev.rtmkrptn.modernchat.chat;

import dev.rtmkrptn.modernchat.design.Space;

import com.mojang.blaze3d.platform.InputConstants;
import dev.rtmkrptn.modernchat.clipboard.ClipboardHistory;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * The clipboard history as a popup above the chat toolbar, in the emoji picker's style: what
 * you copied, newest first, each as a card with up to two lines of its text. Click one to paste
 * it into your message; the × on a hovered card removes it. A search field filters the list.
 */
public final class ClipboardPopup {
    private static final int PAD = 6;
    private static final int TITLE_H = 12;
    private static final int SEARCH_H = 14;
    private static final int FOOTER_H = 10;
    private static final int M = Space.M;
    public static final int WIDTH = 200;
    public static final int HEIGHT = EmojiPopup.HEIGHT;
    private static final int LIST_W = WIDTH - 2 * PAD;
    private static final int ROW_PAD = 3;
    private static final int ROW_GAP = 2;
    private static final int CLOSE_W = 12;

    private static final int PANEL = dev.rtmkrptn.modernchat.design.Chrome.PANEL;
    private static final int BORDER = dev.rtmkrptn.modernchat.design.Chrome.BORDER;
    private static final int FIELD = dev.rtmkrptn.modernchat.design.Chrome.FIELD;
    private static final int FOCUS = dev.rtmkrptn.modernchat.design.Chrome.FOCUS;
    private static final int CARD = dev.rtmkrptn.modernchat.design.Chrome.CARD;
    private static final int HOVER = dev.rtmkrptn.modernchat.design.Chrome.HOVER;
    private static final int MUTED = dev.rtmkrptn.modernchat.design.Chrome.MUTED;
    private static final int DANGER = dev.rtmkrptn.modernchat.design.Chrome.DANGER;

    private static @Nullable ClipboardPopup current;

    private final Font font;
    private final int x;
    private final int y;
    private final EditBox search;
    private final Consumer<String> onPaste;
    private final List<Row> rows = new ArrayList<>();
    private int contentHeight;
    /** What the history looked like at the last rebuild: a copy made while open shows up at once. */
    private int seenSize = -1;
    private @Nullable String seenFirst;
    private double scrollTarget;
    private double scroll;
    private long lastNanos;
    /** "Clear all" asks again before clearing; until when the second click counts. */
    private long confirmClearUntil;

    private record Row(String entry, List<String> lines, int top, int height) {
    }

    public ClipboardPopup(Font font, int x, int y, Consumer<String> onPaste) {
        this.font = font;
        this.x = x;
        this.y = y;
        this.onPaste = onPaste;
        this.search = new EditBox(font, x + PAD + 4, searchTop() + 3, LIST_W - 8, 9, dev.rtmkrptn.modernchat.Lang.c("clipboard.search"));
        search.setBordered(false);
        search.setMaxLength(64);
        search.setResponder(s -> {
            scrollTarget = 0;
            rebuild();
        });
        search.setFocused(true);
        rebuild();
        current = this;
    }

    /** The open popup, for tests. */
    public static @Nullable ClipboardPopup current() {
        return current;
    }

    public void close() {
        if (current == this) current = null;
    }

    public boolean contains(double mx, double my) {
        return mx >= x && mx < x + WIDTH && my >= y && my < y + HEIGHT;
    }

    /** For tests: the entries shown, top first. */
    public List<String> shown() {
        return rows.stream().map(Row::entry).toList();
    }

    /** For tests: as if the card at {@code index} were clicked. */
    public void paste(int index) {
        onPaste.accept(rows.get(index).entry());
    }

    public void setQuery(String query) {
        search.setValue(query);
    }

    private int searchTop() {
        return y + PAD + TITLE_H + M;
    }

    private int listTop() {
        return searchTop() + SEARCH_H + M;
    }

    private int listH() {
        return y + HEIGHT - PAD - FOOTER_H - M - listTop();
    }

    private double maxScroll() {
        return Math.max(0, contentHeight - listH());
    }

    private void rebuild() {
        List<String> entries = ClipboardHistory.entries();
        seenSize = entries.size();
        seenFirst = entries.isEmpty() ? null : entries.getFirst();
        rows.clear();
        String q = search.getValue().trim().toLowerCase(Locale.ROOT);
        int top = 0;
        int textW = LIST_W - 2 * ROW_PAD - CLOSE_W;
        for (String entry : ClipboardHistory.entries()) {
            if (!q.isEmpty() && !entry.toLowerCase(Locale.ROOT).contains(q)) continue;
            List<String> lines = preview(entry, textW);
            int h = lines.size() * 9 + 2 * ROW_PAD;
            rows.add(new Row(entry, lines, top, h));
            top += h + ROW_GAP;
        }
        contentHeight = Math.max(0, top - ROW_GAP);
    }

    /** Up to two lines of the entry, on one line's worth of whitespace, broken at a space where it can be. */
    private List<String> preview(String entry, int w) {
        String text = entry.replaceAll("\\s+", " ").trim();
        String first = font.plainSubstrByWidth(text, w);
        if (first.length() >= text.length()) return List.of(text);
        int space = first.lastIndexOf(' ');
        if (space > first.length() / 2) first = first.substring(0, space);
        String rest = text.substring(first.length()).stripLeading();
        String second = font.width(rest) <= w ? rest : font.plainSubstrByWidth(rest, w - font.width("…")) + "…";
        return List.of(first, second);
    }

    public void render(GuiGraphicsExtractor g, int mx, int my, float partialTick) {
        List<String> entries = ClipboardHistory.entries();
        if (entries.size() != seenSize || (!entries.isEmpty() && entries.getFirst() != seenFirst)) rebuild();
        long now = System.nanoTime();
        double dt = lastNanos == 0 ? 0 : Math.min(0.1, (now - lastNanos) / 1e9);
        lastNanos = now;
        scrollTarget = Math.clamp(scrollTarget, 0, maxScroll());
        scroll += (scrollTarget - scroll) * dev.rtmkrptn.modernchat.design.motion.Motion.ease(dt, dev.rtmkrptn.modernchat.design.motion.Motion.POPUP_SCROLL);
        if (Math.abs(scrollTarget - scroll) < 0.3) scroll = scrollTarget;

        rounded(g, x, y, x + WIDTH, y + HEIGHT, BORDER);
        rounded(g, x + 1, y + 1, x + WIDTH - 1, y + HEIGHT - 1, PANEL);

        // Title, and "Clear all" on the right.
        int tx = x + PAD;
        int ty = y + PAD + 2;
        g.text(font, dev.rtmkrptn.modernchat.Lang.t("clipboard.title"), tx, ty, dev.rtmkrptn.modernchat.design.Chrome.TEXT, false);
        if (!ClipboardHistory.entries().isEmpty()) {
            boolean confirming = System.currentTimeMillis() < confirmClearUntil;
            String clear = dev.rtmkrptn.modernchat.Lang.t(confirming ? "clipboard.clear_confirm" : "clipboard.clear_all");
            int cx = x + WIDTH - PAD - font.width(clear);
            boolean hover = mx >= cx && mx < x + WIDTH - PAD && my >= ty - 2 && my < ty + 10;
            g.text(font, clear, cx, ty, confirming || hover ? DANGER : MUTED, false);
        }

        // Search field.
        int fx0 = x + PAD;
        int fy0 = searchTop();
        rounded(g, fx0, fy0, fx0 + LIST_W, fy0 + SEARCH_H, FOCUS);
        rounded(g, fx0 + 1, fy0 + 1, fx0 + LIST_W - 1, fy0 + SEARCH_H - 1, FIELD);
        dev.rtmkrptn.modernchat.compat.Mc.extractWidget(search, g, mx, my, partialTick);
        if (search.getValue().isEmpty()) g.text(font, dev.rtmkrptn.modernchat.Lang.t("clipboard.search_hint"), search.getX() + 1, search.getY(), MUTED, false);

        int lx = x + PAD;
        int ly = listTop();
        int lh = listH();
        if (rows.isEmpty()) {
            boolean searching = !search.getValue().isBlank();
            String[] lines = searching ? new String[]{dev.rtmkrptn.modernchat.Lang.t("clipboard.no_matches")}
                    : new String[]{dev.rtmkrptn.modernchat.Lang.t("clipboard.empty.1"), "", dev.rtmkrptn.modernchat.Lang.t("clipboard.empty.2"), dev.rtmkrptn.modernchat.Lang.t("clipboard.empty.3"), dev.rtmkrptn.modernchat.Lang.t("clipboard.empty.4")};
            int cy = ly + (lh - lines.length * 10) / 2;
            for (String line : lines) {
                g.text(font, line, lx + (LIST_W - font.width(line)) / 2, cy, MUTED, false);
                cy += 10;
            }
        } else {
            g.enableScissor(lx, ly, lx + LIST_W, ly + lh);
            boolean inList = mx >= lx && mx < lx + LIST_W && my >= ly && my < ly + lh;
            for (Row row : rows) {
                int top = ly + row.top() - (int) Math.round(scroll);
                if (top + row.height() < ly || top > ly + lh) continue;
                boolean hover = inList && my >= top && my < top + row.height();
                rounded(g, lx, top, lx + LIST_W, top + row.height(), hover ? HOVER : CARD);
                int textY = top + ROW_PAD + 1;
                for (String line : row.lines()) {
                    g.text(font, line, lx + ROW_PAD, textY, dev.rtmkrptn.modernchat.design.Chrome.TEXT_SOFT, false);
                    textY += 9;
                }
                if (hover) {
                    int bx = lx + LIST_W - CLOSE_W;
                    boolean onClose = mx >= bx;
                    g.text(font, "×", bx + (CLOSE_W - font.width("×")) / 2, top + (row.height() - 8) / 2,
                            onClose ? DANGER : MUTED, false);
                    if (onClose) g.setTooltipForNextFrame(font, dev.rtmkrptn.modernchat.Lang.c("clipboard.remove"), mx, my);
                    else if (row.lines().size() > 1 && row.entry().length() > 60) {
                        String full = row.entry().length() > 600 ? row.entry().substring(0, 600) + "…" : row.entry();
                        g.setTooltipForNextFrame(font, font.split(Component.literal(full), 220), mx, my);
                    }
                }
            }
            g.disableScissor();
            if (maxScroll() > 0) {
                float thumb = Math.max(10, lh * (float) lh / contentHeight);
                int thumbY = ly + Math.round((float) (scroll / maxScroll()) * (lh - thumb));
                g.fill(x + WIDTH - 4, thumbY, x + WIDTH - 2, thumbY + Math.round(thumb), dev.rtmkrptn.modernchat.design.Chrome.SCROLL_THUMB);
            }
        }

        String hint = dev.rtmkrptn.modernchat.Lang.t("clipboard.hint");
        int maxHint = WIDTH - 2 * PAD;
        if (font.width(hint) > maxHint) hint = font.plainSubstrByWidth(hint, maxHint - font.width("…")) + "…";
        g.text(font, hint, x + (WIDTH - font.width(hint)) / 2, y + HEIGHT - PAD - FOOTER_H + 2, MUTED, false);
    }

    private static void rounded(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int color) {
        g.fill(x0 + 1, y0, x1 - 1, y1, color);
        g.fill(x0, y0 + 1, x0 + 1, y1 - 1, color);
        g.fill(x1 - 1, y0 + 1, x1, y1 - 1, color);
    }

    // ---- input --------------------------------------------------------------------------------

    /** Returns true when the click was on the popup (and is used up). */
    public boolean mouseClicked(double mx, double my) {
        if (!contains(mx, my)) return false;
        int ty = y + PAD + 2;
        if (my >= ty - 2 && my < ty + 10 && mx >= x + WIDTH / 2 && !ClipboardHistory.entries().isEmpty()) {
            if (System.currentTimeMillis() < confirmClearUntil) {
                ClipboardHistory.clear();
                confirmClearUntil = 0;
                rebuild();
            } else {
                confirmClearUntil = System.currentTimeMillis() + 3000;
            }
            return true;
        }
        int lx = x + PAD;
        int ly = listTop();
        if (mx >= lx && mx < lx + LIST_W && my >= ly && my < ly + listH()) {
            double local = my - ly + scroll;
            for (Row row : rows) {
                if (local >= row.top() && local < row.top() + row.height()) {
                    if (mx >= lx + LIST_W - CLOSE_W) {
                        ClipboardHistory.remove(row.entry());
                        rebuild();
                    } else {
                        onPaste.accept(row.entry());
                    }
                    return true;
                }
            }
        }
        return true;
    }

    public void mouseScrolled(double amount) {
        scrollTarget = Math.clamp(scrollTarget - amount * 24, 0, maxScroll());
    }

    /** Typing goes to the search field (Enter is the chat's: it sends). Returns false for Escape. */
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == InputConstants.KEY_ESCAPE) return false;
        search.keyPressed(event);
        return true;
    }

    public void charTyped(CharacterEvent event) {
        search.charTyped(event);
    }
}
