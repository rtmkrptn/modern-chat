package dev.rtmkrptn.modernchat.chat;


import dev.rtmkrptn.modernchat.emoji.ColorEmoji;
import dev.rtmkrptn.modernchat.mixin.ChatComponentAccessor;
import dev.rtmkrptn.modernchat.render.ChatRenderState;
import dev.rtmkrptn.modernchat.render.MediaSpacer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix3x2f;
import org.joml.Vector2f;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Selecting chat text with the mouse, as in a text editor: press on a message and drag to
 * select, double-click to select a word, Ctrl/Cmd+C to copy. The selection shows blue behind the
 * text. A plain click still clicks links and pictures; only a drag starts a selection.
 *
 * <p>Positions are a chat line and a character in it. Each drawn frame records where every
 * visible line went on screen (its pose), so the mouse maps back to a character wherever Modern Chat
 * moved the line.
 *
 * <p>Render thread only.
 */
public final class ChatSelection {
    /** Pixels the mouse must move with the button down before a press becomes a selection. */
    private static final double DRAG_START = 2;
    /** Opaque, bright and saturated, so it stands out on the blue bubbles too (own ones especially). */
    private static final int HIGHLIGHT = dev.rtmkrptn.modernchat.design.Chrome.SELECTION;
    private static final int PUA = 0xF0000;

    /** A place between characters: before character {@code ch} of {@code line}. */
    public record Pos(GuiMessage.Line line, int ch) {
    }

    private record Visible(GuiMessage.Line line, Matrix3x2f pose, Matrix3x2f inverse, int messageY) {
    }

    private static final List<Visible> visible = new ArrayList<>();
    private static long visibleFrame = -1;

    private static @Nullable Pos anchor;
    private static @Nullable Pos focus;
    private static boolean pressed;
    private static boolean selecting;
    private static double pressX;
    private static double pressY;
    private static double mouseX;
    private static double mouseY;

    private ChatSelection() {
    }

    /** Logs selection steps in the dev client only, to find why a selection did not work. */
    public static void debug(String what) {
        if (net.fabricmc.loader.api.FabricLoader.getInstance().isDevelopmentEnvironment()) {
            dev.rtmkrptn.modernchat.ModernChatClient.LOGGER.info("[selection] {}", what);
        }
    }

    // ---- recording where lines are drawn ----------------------------------------------------

    /** Called for each line as it is drawn, with the line moved into place; {@code messageY} is its text y. */
    public static void record(GuiGraphicsExtractor g, GuiMessage.Line line, int messageY) {
        long frame = ChatRenderState.frame();
        if (frame != visibleFrame) {
            visible.clear();
            visibleFrame = frame;
        }
        Matrix3x2f pose = new Matrix3x2f(g.pose());
        visible.add(new Visible(line, pose, new Matrix3x2f(pose).invert(), messageY));
    }

    /** The character boundary under the mouse, on the nearest line drawn last frame. */
    private static @Nullable Pos hit(double mx, double my, boolean strict) {
        Visible best = null;
        double bestDist = Double.MAX_VALUE;
        for (Visible v : visible) {
            Vector2f top = v.pose().transformPosition(0, v.messageY() - 1, new Vector2f());
            Vector2f bottom = v.pose().transformPosition(0, v.messageY() + 8, new Vector2f());
            double d = my < top.y ? top.y - my : my >= bottom.y ? my - bottom.y + 0.001 : 0;
            if (d < bestDist) {
                bestDist = d;
                best = v;
            }
        }
        // A press counts on the whole row of a message, padding included, not just on its letters.
        float rowSlack = 3 * Math.abs(best == null ? 1 : best.pose().m11());
        if (best == null || (strict && bestDist > rowSlack)) return null;
        Vector2f local = best.inverse().transformPosition((float) mx, (float) my, new Vector2f());
        if (strict && (local.x < -24 || local.x > width(best.line()) + 24)) return null;
        // The sender's name is not part of the message: a press on it starts at the text.
        int min = nameLength(best.line());
        if (strict && min >= glyphs(best.line()).size()) return null; // a row that is only the name
        return new Pos(best.line(), Math.max(min, charAt(best.line(), local.x)));
    }

    // ---- characters -------------------------------------------------------------------------

    private record Glyph(int codepoint, float left, float right, net.minecraft.network.chat.Style style) {
    }

    private static List<Glyph> glyphs(GuiMessage.Line line) {
        List<Glyph> out = new ArrayList<>();
        if (line.content() instanceof MediaSpacer) return out;
        Font font = Minecraft.getInstance().font;
        float[] x = {0};
        line.content().accept((index, style, cp) -> {
            float w = font.width(FormattedCharSequence.codepoint(cp, style));
            out.add(new Glyph(cp, x[0], x[0] + w, style));
            x[0] += w;
            return true;
        });
        return out;
    }

    private static String lineString(GuiMessage.Line line) {
        StringBuilder sb = new StringBuilder();
        for (Glyph g : glyphs(line)) appendCodepoint(sb, g.codepoint());
        return sb.toString();
    }

    private static float width(GuiMessage.Line line) {
        List<Glyph> g = glyphs(line);
        return g.isEmpty() ? 0 : g.getLast().right();
    }

    /** The boundary nearest to {@code x}: before the character whose middle is right of it. */
    private static int charAt(GuiMessage.Line line, float x) {
        List<Glyph> g = glyphs(line);
        for (int i = 0; i < g.size(); i++) {
            if (x < (g.get(i).left() + g.get(i).right()) / 2) return i;
        }
        return g.size();
    }

    /**
     * How many characters at the start of {@code line} are the sender's name (with its brackets
     * and the space after it), which selection leaves out: the message's first line only. A
     * Messenger name row is all name.
     */
    private static int nameLength(GuiMessage.Line line) {
        List<GuiMessage.Line> lines = lines();
        int i = indexOf(lines, line);
        if (i < 0 || (i + 1 < lines.size() && lines.get(i + 1).parent() == line.parent())) return 0;
        ChatMessages.Meta meta = ChatMessages.meta(line.parent().content());
        String name = meta == null ? null : meta.senderName();
        if (name == null || name.isEmpty()) return 0;
        StringBuilder raw = new StringBuilder();
        for (Glyph g : glyphs(line)) raw.appendCodePoint(g.codepoint());
        String text = raw.toString();
        for (String prefix : new String[]{"<" + name + "> ", "<" + name + ">", name + ": ", name + " "}) {
            if (text.startsWith(prefix)) return prefix.codePointCount(0, prefix.length());
        }
        if (text.strip().equals(name)) return text.codePointCount(0, text.length());
        return 0;
    }

    /** The style of the chat character under the mouse (as drawn last frame), or null. */
    public static net.minecraft.network.chat.@Nullable Style styleAt(double mx, double my) {
        Visible best = null;
        for (Visible v : visible) {
            Vector2f top = v.pose().transformPosition(0, v.messageY() - 1, new Vector2f());
            Vector2f bottom = v.pose().transformPosition(0, v.messageY() + 8, new Vector2f());
            if (my >= top.y && my < bottom.y) best = v;
        }
        if (best == null) return null;
        Vector2f local = best.inverse().transformPosition((float) mx, (float) my, new Vector2f());
        for (Glyph g : glyphs(best.line())) {
            if (local.x >= g.left() && local.x < g.right()) return g.style();
        }
        return null;
    }

    // ---- mouse --------------------------------------------------------------------------------

    /** A press: clears any selection; a drag from here will select. Returns whether it was on chat text. */
    public static boolean press(double mx, double my, boolean doubleClick) {
        clear();
        Pos at = hit(mx, my, true);
        debug("press " + Math.round(mx) + "," + Math.round(my) + " lines drawn=" + visible.size()
                + (at == null ? " -> not on chat text" : " -> char " + at.ch() + " of '" + lineString(at.line()) + "'"));
        if (at == null) return false;
        if (doubleClick) {
            selectWord(at);
            return true;
        }
        pressed = true;
        pressX = mx;
        pressY = my;
        mouseX = mx;
        mouseY = my;
        anchor = at;
        return true;
    }

    /** Whether the left button went down on chat text and has not come up yet. */
    public static boolean mouseDown() {
        return pressed;
    }

    /** Returns true while the drag belongs to a selection (and should not reach anything else). */
    public static boolean drag(double mx, double my) {
        if (!pressed) return false;
        mouseX = mx;
        mouseY = my;
        if (!selecting && Math.hypot(mx - pressX, my - pressY) < DRAG_START) return true;
        if (!selecting) debug("drag started");
        selecting = true;
        Pos at = hit(mx, my, false);
        if (at != null) focus = at;
        return true;
    }

    public static boolean release() {
        if (pressed) debug("release: selected '" + text() + "'");
        boolean was = pressed;
        pressed = false;
        if (focus == null) anchor = null;
        selecting = false;
        return was;
    }

    /** Each frame while dragging: scrolls when the mouse is above or below the chat, and follows it. */
    public static void tick() {
        if (!selecting || visible.isEmpty()) return;
        float top = Float.MAX_VALUE;
        float bottom = -Float.MAX_VALUE;
        for (Visible v : visible) {
            top = Math.min(top, v.pose().transformPosition(0, v.messageY() - 1, new Vector2f()).y);
            bottom = Math.max(bottom, v.pose().transformPosition(0, v.messageY() + 8, new Vector2f()).y);
        }
        if (mouseY < top + 4) SmoothScroll.scrollBy(Math.min(12, (top + 4 - mouseY) / 3 + 1));
        else if (mouseY > bottom - 2 && mouseY < bottom + 40) SmoothScroll.scrollBy(-Math.min(12, (mouseY - bottom + 2) / 3 + 1));
        Pos at = hit(mouseX, mouseY, false);
        if (at != null) focus = at;
    }

    private static void selectWord(Pos at) {
        List<Glyph> g = glyphs(at.line());
        int i = Math.min(at.ch(), g.size() - 1);
        if (i < 0) return;
        if (Character.isWhitespace(g.get(i).codepoint()) && i > 0) i--;
        int min = nameLength(at.line());
        if (i < min) return;
        int start = i;
        int end = i;
        while (start > min && !Character.isWhitespace(g.get(start - 1).codepoint())) start--;
        while (end < g.size() && !Character.isWhitespace(g.get(end).codepoint())) end++;
        anchor = new Pos(at.line(), start);
        focus = new Pos(at.line(), end);
    }

    public static void clear() {
        anchor = null;
        focus = null;
        pressed = false;
        selecting = false;
    }

    // ---- the selection ----------------------------------------------------------------------

    private static List<GuiMessage.Line> lines() {
        ChatComponent chat = dev.rtmkrptn.modernchat.compat.Mc.chat();
        return ((ChatComponentAccessor) chat).modernchat$trimmedMessages();
    }

    /** Index of {@code line} in the chat (0 is the newest), or -1 if the chat was laid out again. */
    private static int indexOf(List<GuiMessage.Line> lines, GuiMessage.Line line) {
        for (int i = 0; i < lines.size(); i++) if (lines.get(i) == line) return i;
        return -1;
    }

    /** Start and end, top first, as {line index, char}; null when there is no selection. */
    private static int @Nullable [] range() {
        if (anchor == null || focus == null) return null;
        List<GuiMessage.Line> lines = lines();
        int ai = indexOf(lines, anchor.line());
        int fi = indexOf(lines, focus.line());
        if (ai < 0 || fi < 0) {
            clear();
            return null;
        }
        // Older lines (higher index) come first in reading order.
        boolean anchorFirst = ai > fi || (ai == fi && anchor.ch() <= focus.ch());
        int[] r = anchorFirst ? new int[]{ai, anchor.ch(), fi, focus.ch()} : new int[]{fi, focus.ch(), ai, anchor.ch()};
        if (r[0] == r[2] && r[1] == r[3]) return null;
        return r;
    }

    public static boolean hasSelection() {
        return range() != null;
    }

    /**
     * Line-local x range to highlight on {@code line}, or null. The end of a line inside the
     * selection gets a little extra, so a selected line break shows.
     */
    public static float @Nullable [] highlight(GuiMessage.Line line) {
        if (!(dev.rtmkrptn.modernchat.compat.Mc.screen() instanceof ChatScreen)) return null;
        int[] r = range();
        if (r == null) return null;
        int i = indexOf(lines(), line);
        if (i < 0 || i > r[0] || i < r[2]) return null;
        List<Glyph> g = glyphs(line);
        int min = nameLength(line);
        if (min >= g.size()) return null; // a name row: never selected
        int from = Math.max(min, i == r[0] ? Math.min(r[1], g.size()) : 0);
        int to = i == r[2] ? Math.min(r[3], g.size()) : g.size();
        if (to <= from && i == r[2]) return null;
        float x0 = from < g.size() ? g.get(from).left() : (g.isEmpty() ? 0 : g.getLast().right());
        float x1 = to > 0 && !g.isEmpty() ? g.get(to - 1).right() : 0;
        if (i != r[2]) x1 += 3; // the line break is selected too
        return x1 > x0 ? new float[]{x0, x1} : null;
    }

    public static int highlightColor() {
        return HIGHLIGHT;
    }

    /** The selected text: wrapped lines joined back up, messages on their own lines, emoji as emoji. */
    public static String text() {
        int[] r = range();
        if (r == null) return "";
        List<GuiMessage.Line> lines = lines();
        StringBuilder out = new StringBuilder();
        for (int i = r[0]; i >= r[2]; i--) {
            GuiMessage.Line line = lines.get(i);
            List<Glyph> g = glyphs(line);
            int min = nameLength(line);
            if (min >= g.size() && !g.isEmpty()) continue; // a name row
            int from = Math.max(min, i == r[0] ? Math.min(r[1], g.size()) : 0);
            int to = i == r[2] ? Math.min(r[3], g.size()) : g.size();
            // A wrapped line starts with vanilla's one-space indent: the space the wrap took.
            if (i != r[0] && from == 0 && !g.isEmpty() && g.getFirst().codepoint() == ' '
                    && lines.get(i + 1).parent() == line.parent()) {
                from = 1;
                out.append(' ');
            }
            for (int c = from; c < to; c++) appendCodepoint(out, g.get(c).codepoint());
            if (i > r[2] && line.endOfEntry() && out.length() > 0 && out.charAt(out.length() - 1) != '\n') out.append('\n');
        }
        return out.toString().strip();
    }

    private static void appendCodepoint(StringBuilder out, int cp) {
        if (cp >= PUA && cp < PUA + 0x10000) {
            int index = cp - PUA;
            List<ColorEmoji.Entry> all = ColorEmoji.entries();
            if (index < all.size() && all.get(index).index() == index) {
                out.append(all.get(index).text());
                return;
            }
            for (ColorEmoji.Entry e : all) {
                if (e.index() == index) {
                    out.append(e.text());
                    return;
                }
            }
        }
        out.appendCodePoint(cp);
    }

    private static long copiedAt;

    /** Copies the selection to the clipboard; returns whether there was one. */
    public static boolean copy() {
        String text = text();
        debug("copy: '" + text + "'");
        if (text.isEmpty()) return false;
        Minecraft.getInstance().keyboardHandler.setClipboard(text);
        copiedAt = System.currentTimeMillis();
        dev.rtmkrptn.modernchat.ModernChatClient.LOGGER.info("Copied {} characters from chat", text.length());
        return true;
    }

    /** A short "Copied" label inside the input bar, ending at {@code right}, fading out after a copy. */
    public static void drawCopied(GuiGraphicsExtractor g, int right, int screenHeight) {
        long age = System.currentTimeMillis() - copiedAt;
        if (age > 1200) return;
        float a = age < 900 ? 1 : 1 - (age - 900) / 300f;
        Font font = Minecraft.getInstance().font;
        String label = dev.rtmkrptn.modernchat.Lang.t("selection.copied");
        int w = font.width(label);
        int x1 = right;
        int x0 = x1 - w - 8;
        int y1 = screenHeight - 4;
        int y0 = y1 - 10;
        int bg = net.minecraft.util.ARGB.color(Math.round(a * 230), dev.rtmkrptn.modernchat.design.Chrome.TOAST_RGB);
        g.fill(x0 + 1, y0, x1 - 1, y1, bg);
        g.fill(x0, y0 + 1, x1, y1 - 1, bg);
        g.text(font, label, x0 + 4, y0 + 1, net.minecraft.util.ARGB.color(Math.round(a * 255), 0xFFFFFF), false);
    }

    /** For tests: the GUI point at boundary {@code ch} of a line drawn last frame, mid-height; or null. */
    public static float @Nullable [] screenPoint(GuiMessage.Line line, int ch) {
        for (Visible v : visible) {
            if (v.line() != line) continue;
            List<Glyph> g = glyphs(line);
            float x = ch <= 0 || g.isEmpty() ? 0 : ch >= g.size() ? g.getLast().right() : g.get(ch).left();
            Vector2f p = v.pose().transformPosition(x, v.messageY() + 3.5f, new Vector2f());
            return new float[]{p.x, p.y};
        }
        return null;
    }

    /** For tests: selects from the start of one line's character to another's. */
    public static void select(GuiMessage.Line from, int fromCh, GuiMessage.Line to, int toCh) {
        anchor = new Pos(from, fromCh);
        focus = new Pos(to, toCh);
    }
}
