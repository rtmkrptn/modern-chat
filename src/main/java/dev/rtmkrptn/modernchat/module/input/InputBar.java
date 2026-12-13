package dev.rtmkrptn.modernchat.module.input;

import dev.rtmkrptn.modernchat.Lang;
import dev.rtmkrptn.modernchat.api.ChatActions;
import dev.rtmkrptn.modernchat.chat.ChatIcons;
import dev.rtmkrptn.modernchat.design.Design;
import dev.rtmkrptn.modernchat.design.DesignSystem;
import dev.rtmkrptn.modernchat.design.token.Values;
import dev.rtmkrptn.modernchat.element.ActionButton;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;

import static dev.rtmkrptn.modernchat.design.token.DesignTokens.*;

/**
 * The input bar's buttons and the shade behind "more", for one open chat. The bar holds the
 * buttons the player put there, as many as fit beside the text box; "more" opens the shade with
 * the rest. Arranging works as on a phone: in the shade press "Arrange" (or right-click a bar
 * button), then drag buttons between the bar and the shade, or use their + and −; click one to
 * set its shortcut, or make a button of your own.
 *
 * <p>It decides what is where; the design system draws it ({@link ActionButton}).
 */
public final class InputBar {
    /** The open chat screen holds its bar (see ChatScreenMixin). */
    public interface Holder {
        @Nullable InputBar modernchat$inputBar();
    }

    /**
     * What only the chat screen can do for its bar.
     *
     * @param toggleEmoji     opens or closes the emoji picker above the given x
     * @param toggleClipboard opens or closes the clipboard history above the given x
     * @param closePopups     closes both: the shade takes their place
     * @param send            sends text as typed; chat closes unless the player has a draft in the box
     * @param openOver        opens the screen it builds; its argument brings the player back to this chat
     */
    public record Chat(Supplier<EditBox> input, Font font, IntSupplier width, IntSupplier height,
                       IntConsumer toggleEmoji, IntConsumer toggleClipboard, Runnable openSettings,
                       Runnable closePopups, Consumer<String> send, Consumer<AbstractWidget> add,
                       Consumer<AbstractWidget> remove, Consumer<Function<Runnable, Screen>> openOver) {
    }

    /** The button that opens the shade. Always in the bar, rightmost; not an action other code sees. */
    private static final ChatActions.Action MORE = new ChatActions.Action() {
        @Override
        public String id() {
            return "modernchat:more";
        }

        @Override
        public Component label() {
            return Lang.c("bar.more");
        }

        @Override
        public Component tooltip() {
            return Lang.c("bar.more.tip");
        }

        @Override
        public ChatActions.Icon icon() {
            return ChatIcons.shape(ChatIcons.Icon.MORE);
        }

        @Override
        public void run(ChatActions.Host host) {
        }
    };

    /** Back from a button's settings, the shade opens again, still arranging. */
    private static boolean reopenArranging;

    private final Chat chat;
    private final List<Placed> placed = new ArrayList<>();
    private List<String> overflow = List.of();
    private boolean ownChrome;
    private int barTop;
    private int barBottom;
    private int popupBottom;
    private int buttonsLeft;
    private boolean shadeOpen;
    private boolean arranging;
    private float scroll;
    private @Nullable Drag drag;

    private record Placed(ChatActions.Action action, AbstractWidget widget) {
        int centerX() {
            return widget.getX() + widget.getWidth() / 2;
        }

        boolean contains(double x, double y) {
            return x >= widget.getX() && x < widget.getX() + widget.getWidth()
                    && y >= widget.getY() && y < widget.getY() + widget.getHeight();
        }
    }

    private static final class Drag {
        final String id;
        final boolean fromBar;
        final double startX;
        final double startY;
        double x;
        double y;
        boolean moved;

        Drag(String id, boolean fromBar, double x, double y) {
            this.id = id;
            this.fromBar = fromBar;
            this.startX = this.x = x;
            this.startY = this.y = y;
        }
    }

    private record Box(int x0, int y0, int x1, int y1) {
        boolean contains(double x, double y) {
            return x >= x0 && x < x1 && y >= y0 && y < y1;
        }
    }

    public InputBar(Chat chat) {
        this.chat = chat;
    }

    private static Values values() {
        return Design.current().values();
    }

    // ---- layout -------------------------------------------------------------------------------

    /** Lays the bar out for the screen as it is now: after init, a resize, and every change. */
    public void build() {
        for (Placed p : placed) chat.remove().accept(p.widget());
        placed.clear();
        DesignSystem design = Design.current();
        Values v = design.values();
        ownChrome = design.ownChrome();
        Font font = chat.font();
        int margin = v.px(SCREEN_MARGIN), s = v.px(SPACE_S), m = v.px(SPACE_M);
        int h = v.px(BAR_BUTTON_HEIGHT);
        // Modern and Messenger: icons inside the bar, right-aligned. Classic: the game's own
        // labelled buttons in a row above the input box.
        ToIntFunction<ChatActions.Action> width = ownChrome
                ? a -> v.px(BAR_BUTTON_WIDTH)
                : a -> font.width(a.label()) + 2 * v.px(BAR_LABEL_PAD);
        int gap = ownChrome ? 0 : s;
        int right;
        int y;
        int room;
        if (ownChrome) {
            barBottom = chat.height().getAsInt() - margin;
            barTop = chat.height().getAsInt() - v.px(INPUT_BAR_HEIGHT);
            y = barTop + (barBottom - barTop - h) / 2;
            right = chat.width().getAsInt() - margin - s;
            room = right - (margin + m) - v.px(INPUT_MIN_WIDTH) - m;
        } else {
            barBottom = chat.height().getAsInt() - v.px(INPUT_BAR_HEIGHT);
            y = barBottom - s - h;
            barTop = y;
            right = chat.width().getAsInt() - margin;
            room = right - margin;
        }
        List<String> ids = InputActions.bar();
        BarLayout.Fit fit = BarLayout.fit(ids, id -> width.applyAsInt(ChatActions.get(id)), width.applyAsInt(MORE), gap, room);
        overflow = fit.overflow();
        List<ChatActions.Action> row = new ArrayList<>();
        for (String id : fit.shown()) row.add(ChatActions.get(id));
        row.add(MORE);
        int x = right;
        for (int i = row.size() - 1; i >= 0; i--) {
            ChatActions.Action action = row.get(i);
            int w = width.applyAsInt(action);
            x -= w;
            int center = x + w / 2;
            AbstractWidget widget = ownChrome
                    ? new ActionButtonWidget(x, y, w, h, action, this)
                    : Button.builder(action.label(), b -> press(action, center)).bounds(x, y, w, h)
                            .tooltip(Tooltip.create(tooltip(action))).build();
            chat.add().accept(widget);
            placed.addFirst(new Placed(action, widget));
            x -= gap;
        }
        buttonsLeft = x + gap;
        popupBottom = barTop - s;
        if (ownChrome) {
            EditBox input = chat.input().get();
            input.setX(margin + m);
            // A row of text is a line less its spacing tall; it sits in the middle of the bar.
            input.setY(barTop + (barBottom - barTop - (font.lineHeight - 1)) / 2);
            input.setWidth(buttonsLeft - m - input.getX());
        }
        if (reopenArranging) {
            reopenArranging = false;
            shadeOpen = true;
            arranging = true;
        }
    }

    /** Where popups (emoji, clipboard, the shade) rest their bottom: just above the bar. */
    public int popupBottom() {
        return popupBottom;
    }

    /** The left edge of the bar's buttons: things in the bar keep left of it. */
    public int buttonsLeft() {
        return buttonsLeft;
    }

    // ---- what the design system is given -------------------------------------------------------

    ActionButton element(ChatActions.Action action, boolean hovered) {
        ActionButton.Edit edit = ActionButton.Edit.NONE;
        if (arranging && action != MORE) {
            boolean lifted = drag != null && drag.moved && drag.id.equals(action.id());
            boolean inBar = placed.stream().anyMatch(p -> p.action() == action);
            edit = lifted ? ActionButton.Edit.LIFTED : inBar ? ActionButton.Edit.REMOVABLE : ActionButton.Edit.ADDABLE;
        }
        ChatActions.State state = action == MORE
                ? (shadeOpen ? ChatActions.State.ACTIVE : ChatActions.State.READY)
                : action.state();
        Shortcut shortcut = action == MORE ? null : InputActions.shortcut(action.id());
        return new ActionButton(action.icon(), state, hovered, edit, action.label().getString(),
                shortcut == null ? null : shortcut.display());
    }

    /** The hover text: what it does, and its shortcut. */
    Component tooltip(ChatActions.Action action) {
        Shortcut shortcut = action == MORE ? null : InputActions.shortcut(action.id());
        if (shortcut == null) return action.tooltip();
        return action.tooltip().copy().append(" (" + shortcut.display() + ")");
    }

    // ---- running buttons ------------------------------------------------------------------------

    /** A bar button was clicked (the arranging clicks never get here: see {@link #mouseClicked}). */
    void press(ChatActions.Action action, int anchorX) {
        if (action == MORE) {
            toggleShade();
            return;
        }
        run(action, anchorX);
    }

    /** Its shortcut was pressed: popups open above its button. */
    public void runFromShortcut(ChatActions.Action action) {
        run(action, anchorOf(action.id()));
    }

    /** The x a popup of {@code id} centres on: its button, or "more" while it is in the shade. */
    public int anchorOf(String id) {
        for (Placed p : placed) if (p.action().id().equals(id)) return p.centerX();
        return placed.getLast().centerX();
    }

    private void run(ChatActions.Action action, int anchorX) {
        if (action.state() == ChatActions.State.UNAVAILABLE) return;
        closeShade();
        action.run(new ChatHost(anchorX));
    }

    /** Open chat, as the actions see it. */
    public final class ChatHost implements ChatActions.Host {
        private final int anchorX;

        private ChatHost(int anchorX) {
            this.anchorX = anchorX;
        }

        /** The chat screen, for Modern Chat's own buttons. */
        public Chat popups() {
            return chat;
        }

        /** The x the button's popup centres on. */
        public int anchorX() {
            return anchorX;
        }

        @Override
        public String text() {
            return chat.input().get().getValue();
        }

        @Override
        public void insert(String text) {
            chat.input().get().insertText(text);
        }

        @Override
        public void setText(String text) {
            chat.input().get().setValue(text);
        }

        @Override
        public void send(String text) {
            chat.send().accept(text);
        }

        @Override
        public boolean chatOpen() {
            return true;
        }
    }

    // ---- the shade ------------------------------------------------------------------------------

    public boolean shadeOpen() {
        return shadeOpen;
    }

    public boolean arranging() {
        return arranging;
    }

    public void toggleShade() {
        if (shadeOpen) {
            closeShade();
            return;
        }
        chat.closePopups().run();
        shadeOpen = true;
        scroll = 0;
    }

    /** Opens the shade, arranging: from a right-click on a bar button. */
    public void arrange() {
        chat.closePopups().run();
        shadeOpen = true;
        arranging = true;
    }

    public void closeShade() {
        shadeOpen = false;
        arranging = false;
        drag = null;
    }

    /** The buttons in the shade now. */
    public List<ChatActions.Action> shadeActions() {
        return InputActions.shade(overflow);
    }

    /** The ids of the buttons in the bar now, left to right ("more" left out). */
    public List<String> shown() {
        return placed.stream().map(Placed::action).filter(a -> a != MORE).map(ChatActions.Action::id).toList();
    }

    private int tiles() {
        return shadeActions().size() + (arranging ? 1 : 0);
    }

    private int rows(int tiles) {
        int columns = values().px(SHADE_COLUMNS);
        return Math.max(1, (tiles + columns - 1) / columns);
    }

    private Box shadeBox() {
        Values v = values();
        int columns = v.px(SHADE_COLUMNS), pad = v.px(SHADE_PAD), gap = v.px(SHADE_GAP);
        int visibleRows = Math.min(rows(tiles()), v.px(SHADE_MAX_ROWS));
        int w = 2 * pad + columns * v.px(SHADE_TILE_WIDTH) + (columns - 1) * gap;
        int h = 2 * pad + v.px(SHADE_HEADER) + gap + visibleRows * v.px(SHADE_TILE_HEIGHT) + (visibleRows - 1) * gap;
        int margin = v.px(SCREEN_MARGIN);
        int x1 = chat.width().getAsInt() - margin;
        int x0 = Math.max(margin, x1 - w);
        return new Box(x0, popupBottom - h, x1, popupBottom);
    }

    private Box gridBox(Box shade) {
        Values v = values();
        int pad = v.px(SHADE_PAD);
        return new Box(shade.x0() + pad, shade.y0() + pad + v.px(SHADE_HEADER) + v.px(SHADE_GAP), shade.x1() - pad, shade.y1() - pad);
    }

    private Box tileBox(Box grid, int index) {
        Values v = values();
        int columns = v.px(SHADE_COLUMNS), tw = v.px(SHADE_TILE_WIDTH), th = v.px(SHADE_TILE_HEIGHT), gap = v.px(SHADE_GAP);
        int col = index % columns, row = index / columns;
        int x = grid.x0() + col * (tw + gap);
        int y = grid.y0() + row * (th + gap) - Math.round(scroll);
        return new Box(x, y, x + tw, y + th);
    }

    private float maxScroll(Box grid) {
        Values v = values();
        int rows = rows(tiles());
        int content = rows * v.px(SHADE_TILE_HEIGHT) + (rows - 1) * v.px(SHADE_GAP);
        return Math.max(0, content - (grid.y1() - grid.y0()));
    }

    /** "Arrange" or "Done" at the right of the shade's title row. */
    private Box toggleBox(Box shade) {
        Values v = values();
        Font font = chat.font();
        int pad = v.px(SHADE_PAD);
        String text = Lang.t(arranging ? "bar.done" : "bar.arrange");
        int right = shade.x1() - pad;
        return new Box(right - font.width(text), shade.y0() + pad, right, shade.y0() + pad + v.px(SHADE_HEADER));
    }

    private int tileAt(double mx, double my) {
        Box grid = gridBox(shadeBox());
        if (!grid.contains(mx, my)) return -1;
        for (int i = 0; i < tiles(); i++) if (tileBox(grid, i).contains(mx, my)) return i;
        return -1;
    }

    /** Whether (mx, my) is on the + or − badge of a button in {@code box} (a little more than the badge, to hit it). */
    private static boolean onBadge(Box box, double mx, double my) {
        int size = values().px(EDIT_BADGE) + values().px(SPACE_S);
        return mx >= box.x1() - size && mx < box.x1() + values().px(SPACE_S) && my >= box.y0() - values().px(SPACE_S) && my < box.y0() + size;
    }

    // ---- drawing --------------------------------------------------------------------------------

    /** Draws the shade, the arranging marks and a dragged button, over the chat. */
    public void render(GuiGraphicsExtractor g, int mx, int my) {
        DesignSystem design = Design.current();
        Values v = design.values();
        Font font = chat.font();
        if (!ownChrome && arranging) {
            for (Placed p : placed) {
                if (p.action() == MORE) continue;
                AbstractWidget w = p.widget();
                design.drawEditBadge(g, element(p.action(), false).edit(), w.getX() + w.getWidth(), w.getY());
            }
        }
        if (shadeOpen) {
            g.nextStratum();
            Box shade = shadeBox();
            design.drawShade(g, shade.x0(), shade.y0(), shade.x1(), shade.y1());
            int pad = v.px(SHADE_PAD);
            Box toggle = toggleBox(shade);
            design.drawShadeHeader(g, font, Lang.t(arranging ? "bar.shade.arranging" : "bar.shade.title"),
                    Lang.t(arranging ? "bar.done" : "bar.arrange"), arranging || toggle.contains(mx, my),
                    shade.x0() + pad, toggle.x0(), toggle.y0(), toggle.y1());
            Box grid = gridBox(shade);
            scroll = Math.clamp(scroll, 0, maxScroll(grid));
            List<ChatActions.Action> actions = shadeActions();
            if (tiles() == 0) {
                String hint = Lang.t("bar.shade.empty");
                List<net.minecraft.util.FormattedCharSequence> lines = font.split(Component.literal(hint), grid.x1() - grid.x0());
                int ty = grid.y0() + ((grid.y1() - grid.y0()) - lines.size() * font.lineHeight) / 2;
                for (var line : lines) {
                    g.text(font, line, grid.x0() + ((grid.x1() - grid.x0()) - font.width(line)) / 2, ty, ARGB.opaque(v.get(CHROME_MUTED)), false);
                    ty += font.lineHeight;
                }
            }
            g.enableScissor(grid.x0(), grid.y0() - v.px(SHADE_GAP), grid.x1() + v.px(SHADE_GAP), grid.y1());
            for (int i = 0; i < tiles(); i++) {
                Box tile = tileBox(grid, i);
                boolean hovered = tile.contains(mx, my) && grid.contains(mx, my) && drag == null;
                ActionButton button = i < actions.size()
                        ? element(actions.get(i), hovered)
                        : new ActionButton(ChatIcons.shape(ChatIcons.Icon.ADD), ChatActions.State.READY, hovered,
                                ActionButton.Edit.NEW, Lang.t("bar.new"), null);
                design.drawShadeTile(g, font, button, tile.x0(), tile.y0(), tile.x1() - tile.x0(), tile.y1() - tile.y0());
            }
            g.disableScissor();
        }
        if (drag != null && drag.moved) {
            g.nextStratum();
            if (overBar(mx, my)) {
                int at = dropIndex(mx);
                List<Placed> buttons = placed.stream().filter(p -> p.action() != MORE).toList();
                int markX = at < buttons.size() ? buttons.get(at).widget().getX() : placed.getLast().widget().getX();
                design.drawDropMark(g, markX, barTop, barBottom);
            }
            ChatActions.Action action = ChatActions.get(drag.id);
            if (action != null) {
                int w = v.px(BAR_BUTTON_WIDTH), h = v.px(BAR_BUTTON_HEIGHT);
                design.drawBarButton(g, new ActionButton(action.icon(), action.state(), true, ActionButton.Edit.NONE,
                        action.label().getString(), null), mx - w / 2, my - h / 2, w, h);
            }
        }
    }

    // ---- input ----------------------------------------------------------------------------------

    private @Nullable Placed placedAt(double mx, double my) {
        for (Placed p : placed) if (p.contains(mx, my)) return p;
        return null;
    }

    private boolean overBar(double mx, double my) {
        int margin = values().px(SCREEN_MARGIN);
        return my >= barTop && my < barBottom && mx >= margin && mx < chat.width().getAsInt() - margin;
    }

    /** Where in the bar a button dropped at x goes: before the first shown button whose middle is right of it. */
    private int dropIndex(double mx) {
        int index = 0;
        for (Placed p : placed) {
            if (p.action() == MORE) break;
            if (p.centerX() < mx) index++;
        }
        return index;
    }

    /** A click in open chat, before anything else sees it. True: the bar used it. */
    public boolean mouseClicked(double mx, double my, int button) {
        Placed onBar = placedAt(mx, my);
        if (button == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT && onBar != null) {
            arrange();
            return true;
        }
        if (!shadeOpen) return false;
        Box shade = shadeBox();
        if (shade.contains(mx, my)) {
            if (toggleBox(shade).contains(mx, my)) {
                arranging = !arranging;
                drag = null;
                return true;
            }
            int i = tileAt(mx, my);
            List<ChatActions.Action> actions = shadeActions();
            if (i < 0) return true;
            if (!arranging) {
                run(actions.get(i), placed.getLast().centerX());
                return true;
            }
            if (i == actions.size()) {
                openSettings(null);
                return true;
            }
            ChatActions.Action action = actions.get(i);
            if (onBadge(tileBox(gridBox(shade), i), mx, my)) {
                addToBar(action.id());
                return true;
            }
            drag = new Drag(action.id(), false, mx, my);
            return true;
        }
        if (arranging && onBar != null && onBar.action() != MORE) {
            AbstractWidget w = onBar.widget();
            if (onBadge(new Box(w.getX(), w.getY(), w.getX() + w.getWidth(), w.getY() + w.getHeight()), mx, my)) {
                InputActions.takeFromBar(onBar.action().id());
                build();
                return true;
            }
            drag = new Drag(onBar.action().id(), true, mx, my);
            return true;
        }
        if (onBar != null && onBar.action() == MORE) return false;
        // A click elsewhere puts the shade away; while arranging it is used up doing that.
        boolean wasArranging = arranging;
        closeShade();
        return wasArranging;
    }

    public boolean mouseDragged(double mx, double my) {
        if (drag == null) return false;
        drag.x = mx;
        drag.y = my;
        if (Math.hypot(mx - drag.startX, my - drag.startY) >= values().px(SPACE_M)) drag.moved = true;
        return true;
    }

    public boolean mouseReleased(double mx, double my) {
        if (drag == null) return false;
        Drag done = drag;
        drag = null;
        if (!done.moved) {
            // A click, not a drag: the button's own settings.
            openSettings(done.id);
            return true;
        }
        if (overBar(mx, my)) {
            InputActions.putInBar(done.id, dropIndex(mx));
            build();
        } else if (done.fromBar && shadeOpen && shadeBox().contains(mx, my)) {
            InputActions.takeFromBar(done.id);
            build();
        }
        return true;
    }

    public boolean mouseScrolled(double mx, double my, double amount) {
        if (!shadeOpen || !shadeBox().contains(mx, my)) return false;
        Values v = values();
        scroll -= (float) amount * (v.px(SHADE_TILE_HEIGHT) + v.px(SHADE_GAP));
        return true;
    }

    /** Escape puts the shade away (a drag first), not the chat. True: used. */
    public boolean escape() {
        if (drag != null) {
            drag = null;
            return true;
        }
        if (!shadeOpen) return false;
        closeShade();
        return true;
    }

    /** Puts {@code id} at the end of what shows in the bar, so it is seen there at once. */
    public void addToBar(String id) {
        int shown = shown().size();
        InputActions.putInBar(id, shown);
        build();
        if (!shown().contains(id) && shown > 0) {
            InputActions.putInBar(id, shown - 1);
            build();
        }
    }

    /** A button's settings (shortcut, game key; text and icon for own buttons), or a new own button for null. */
    private void openSettings(@Nullable String id) {
        reopenArranging = true;
        chat.openOver().accept(back -> new ActionScreen(id, back));
    }
}
