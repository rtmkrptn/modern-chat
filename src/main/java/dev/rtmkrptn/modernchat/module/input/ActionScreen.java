package dev.rtmkrptn.modernchat.module.input;

import com.mojang.blaze3d.platform.InputConstants;
import dev.rtmkrptn.modernchat.Lang;
import dev.rtmkrptn.modernchat.api.ChatActions;
import dev.rtmkrptn.modernchat.config.CustomButton;
import dev.rtmkrptn.modernchat.config.ModernChatConfig;
import dev.rtmkrptn.modernchat.design.Chrome;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CommandSuggestions;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Style;
import dev.rtmkrptn.modernchat.chat.EmojiPopup;
import dev.rtmkrptn.modernchat.design.Design;
import dev.rtmkrptn.modernchat.emoji.ColorEmoji;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * One button's settings: its shortcut in open chat and its key in the game; for the player's own
 * buttons also its name, icon, and the command or text it uses. A new own button when opened
 * with no id. Changes count once the player presses Done.
 *
 * <p>A shortcut is taken by pressing it. One the text box needs, or one another button has, is
 * refused with the reason, so a press in chat always means one thing.
 */
public final class ActionScreen extends Screen {
    /** Widest a column gets; narrower when the screen is. */
    private static final int COLUMN = 200;
    private static final int COLUMN_GAP = 12;
    private static final int FIELD_HEIGHT = 20;
    private static final int LABEL_GAP = 11;
    private static final int ROW_GAP = 6;
    /** Where the game lists command suggestions on screens whose field does not sit at the bottom. */
    private static final int GAME_SUGGESTIONS_TOP = 72;
    /** The first label row: so the command field ends just above the game's suggestion list. */
    private static final int TOP = GAME_SUGGESTIONS_TOP - 2 - FIELD_HEIGHT - LABEL_GAP;
    private static final int FIELD_ROW = LABEL_GAP + FIELD_HEIGHT + ROW_GAP;
    /** Longest text a field takes, in characters; the name's own limit is its width. */
    private static final int MAX_TEXT = 256;
    /** Command suggestions shown at once, as many as fit under the field. */
    private static final int SUGGESTION_LINES = 7;
    /** Behind the command's usage line, as in chat. */
    private static final int USAGE_FILL = 0xD0000000;
    /** On the button that opens the emoji picker. */
    private static final String PICKER_FACE = "\uD83D\uDE00";
    /** How long a first click on Delete waits for the second, in milliseconds. */
    private static final long CONFIRM_MS = 3000;

    private final @Nullable String id;
    private final Runnable back;
    /** The own button being edited (a copy, or a new one), or null for another kind of button. */
    private final @Nullable CustomButton own;
    private final boolean isNew;
    private @Nullable Shortcut shortcut;
    private boolean shortcutChanged;
    private boolean capturing;
    private @Nullable Component note;
    private boolean noteIsError;
    private long confirmDeleteUntil;

    private @Nullable Button shortcutButton;
    private int column = COLUMN;
    private @Nullable EditBox iconBox;
    private @Nullable EditBox textBox;
    private @Nullable CommandSuggestions commands;
    private @Nullable EmojiPopup picker;
    private int shortcutX;
    private int shortcutLabelY;
    private int noteY;

    public ActionScreen(@Nullable String id, Runnable back) {
        super(Lang.c(id == null ? "action.new" : "action.title"));
        this.back = back;
        this.isNew = id == null;
        CustomButton found = id == null ? null : CustomActions.find(id);
        if (isNew) {
            own = CustomActions.create();
        } else if (found != null) {
            own = copy(found);
        } else {
            own = null;
        }
        this.id = isNew ? own.id : id;
        this.shortcut = isNew ? null : InputActions.shortcut(id);
    }

    private static CustomButton copy(CustomButton b) {
        CustomButton c = new CustomButton();
        c.id = b.id;
        c.label = b.label;
        c.icon = b.icon;
        c.text = b.text;
        c.send = b.send;
        c.gameKey = b.gameKey;
        return c;
    }

    private ChatActions.@Nullable Action action() {
        return ChatActions.get(id);
    }

    @Override
    protected void init() {
        labels.clear();
        closePicker();
        iconBox = null;
        textBox = null;
        commands = null;
        // An own button has two columns: what it does at the left, how it is run at the right.
        int columns = own != null ? 2 : 1;
        column = Math.min(COLUMN, (width - (columns + 1) * COLUMN_GAP) / columns);
        int left = (width - columns * column - (columns - 1) * COLUMN_GAP) / 2;
        int right = left + (columns - 1) * (column + COLUMN_GAP);
        int contentWidth = right + column - left;
        if (own != null) {
            int y = TOP;
            // The command first, where the game shows command help under a field (as on a command block).
            textBox = field(left, y, column, "action.text", own.text, v -> v, v -> {
                own.text = v;
                if (commands != null) commands.updateCommandInfo();
            });
            commands = new CommandSuggestions(minecraft, this, textBox, font, false, false, 0, SUGGESTION_LINES, false, USAGE_FILL);
            commands.setAllowSuggestions(true);
            commands.updateCommandInfo();
            y += FIELD_ROW;
            addRenderableWidget(Button.builder(sendLabel(), b -> {
                own.send = !own.send;
                b.setMessage(sendLabel());
            }).bounds(left, y, column, FIELD_HEIGHT).build());
            y += FIELD_HEIGHT + ROW_GAP;
            // The name is as long as a tile in the shade shows whole; the icon is one letter or emoji.
            int nameWidth = Design.current().buttonNameWidth();
            field(left, y, column, "action.name", own.label, v -> font.plainSubstrByWidth(v, nameWidth), v -> own.label = v);
            y += FIELD_ROW;
            int pickerSide = FIELD_HEIGHT;
            // A second character typed takes the place of the first.
            iconBox = field(left, y, column - pickerSide - ROW_GAP, "action.icon", Glyphs.first(own.icon), Glyphs::last, v -> own.icon = v);
            addRenderableWidget(Button.builder(ColorEmoji.text(PICKER_FACE, Style.EMPTY), b -> togglePicker())
                    .bounds(left + column - pickerSide, y + LABEL_GAP, pickerSide, FIELD_HEIGHT)
                    .tooltip(Tooltip.create(Lang.c("action.icon.pick"))).build());
        }
        int y = TOP;
        shortcutX = right;
        shortcutLabelY = y;
        y += LABEL_GAP;
        shortcutButton = addRenderableWidget(Button.builder(shortcutLabel(), b -> startCapture())
                .bounds(right, y, column, FIELD_HEIGHT).build());
        y += FIELD_HEIGHT + ROW_GAP;
        addRenderableWidget(Button.builder(gameKeyLabel(), b -> openControls())
                .bounds(right, y, column, FIELD_HEIGHT).build()).active = own != null || gameKey() != null;
        y += FIELD_HEIGHT + ROW_GAP;
        noteY = y;

        // Delete, Cancel, Done in one row along the bottom.
        int bottom = height - FIELD_HEIGHT - ROW_GAP * 2;
        boolean deletable = own != null && !isNew;
        int buttons = deletable ? 3 : 2;
        int w = (contentWidth - (buttons - 1) * ROW_GAP) / buttons;
        int x = left;
        if (deletable) {
            addRenderableWidget(Button.builder(Lang.c("action.delete"), this::delete).bounds(x, bottom, w, FIELD_HEIGHT).build());
            x += w + ROW_GAP;
        }
        addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, b -> back.run()).bounds(x, bottom, w, FIELD_HEIGHT).build());
        x += w + ROW_GAP;
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> done()).bounds(x, bottom, w, FIELD_HEIGHT).build());
    }

    /** A text field with its label above, {@link #FIELD_ROW} high in all. */
    private EditBox field(int x, int y, int w, String labelKey, String value, java.util.function.UnaryOperator<String> fit,
                          java.util.function.Consumer<String> onChange) {
        EditBox box = new EditBox(font, x, y + LABEL_GAP, w, FIELD_HEIGHT, Lang.c(labelKey));
        box.setMaxLength(MAX_TEXT);
        box.setValue(fit.apply(value));
        // What does not fit is cut at once; setting the cut value calls this again with it.
        box.setResponder(v -> {
            String fitted = fit.apply(v);
            if (fitted.equals(v)) {
                onChange.accept(v);
                return;
            }
            box.setValue(fitted);
            // Scrolled for the longer text a moment ago: show the kept text from its start.
            box.moveCursorToStart(false);
            box.moveCursorToEnd(false);
        });
        addRenderableWidget(box);
        labels.add(new Label(Lang.c(labelKey), x, y));
        return box;
    }

    private void togglePicker() {
        if (picker != null) {
            closePicker();
            return;
        }
        if (iconBox == null) return;
        int x = Math.clamp(iconBox.getX(), ROW_GAP, width - EmojiPopup.WIDTH - ROW_GAP);
        int below = iconBox.getY() + FIELD_HEIGHT + ROW_GAP / 2;
        int y = Math.clamp(below, ROW_GAP, height - EmojiPopup.EMOJI_ONLY_HEIGHT - ROW_GAP);
        if (commands != null) commands.hide();
        picker = EmojiPopup.emojiOnly(font, x, y, e -> {
            iconBox.setValue(e.text());
            closePicker();
        });
    }

    private void closePicker() {
        if (picker != null) picker.close();
        picker = null;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (picker != null) {
            if (picker.mouseClicked(event.x(), event.y(), false)) return true;
            closePicker();
        }
        if (commands != null && commands.mouseClicked(event)) return true;
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (picker != null && picker.contains(x, y)) {
            picker.mouseScrolled(scrollY);
            return true;
        }
        if (commands != null && commands.mouseScrolled(scrollY)) return true;
        return super.mouseScrolled(x, y, scrollX, scrollY);
    }

    private record Label(Component text, int x, int y) {
    }

    private final java.util.List<Label> labels = new java.util.ArrayList<>();

    private Component sendLabel() {
        return Lang.c(own != null && own.send ? "action.sends" : "action.types");
    }

    private Component shortcutLabel() {
        if (capturing) return Lang.c("action.shortcut.press");
        return shortcut == null ? Lang.c("action.shortcut.none") : Component.literal(shortcut.display());
    }

    private @Nullable KeyMapping gameKey() {
        if (own != null) return CustomActions.gameKey(own.gameKey);
        ChatActions.Action action = action();
        return action == null ? null : action.gameKey();
    }

    private Component gameKeyLabel() {
        KeyMapping key = gameKey();
        if (key != null) return Lang.c("action.gamekey", key.getTranslatedKeyMessage());
        if (own != null) {
            return Lang.c(CustomActions.freeGameKey() >= 0 ? "action.gamekey.add" : "action.gamekey.full", CustomActions.GAME_KEYS);
        }
        return Lang.c("action.gamekey.none");
    }

    /** The game's Controls, where the key is set like any other; an own button takes a free key first. */
    private void openControls() {
        if (own != null && own.gameKey < 0) {
            int free = CustomActions.freeGameKey();
            if (free < 0) return;
            own.gameKey = free;
        }
        dev.rtmkrptn.modernchat.compat.Mc.setScreen(new KeyBindsScreen(this, minecraft.options));
    }

    private void startCapture() {
        capturing = true;
        note = Lang.c("action.shortcut.how");
        noteIsError = false;
        if (shortcutButton != null) shortcutButton.setMessage(shortcutLabel());
    }

    private void endCapture() {
        capturing = false;
        if (shortcutButton != null) shortcutButton.setMessage(shortcutLabel());
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (picker != null) {
            if (!picker.keyPressed(event)) closePicker();
            return true;
        }
        if (!capturing) {
            if (commands != null && getFocused() == textBox && commands.keyPressed(event)) return true;
            return super.keyPressed(event);
        }
        int key = event.key();
        if (key == InputConstants.KEY_ESCAPE) {
            note = null;
            endCapture();
            return true;
        }
        if (key == InputConstants.KEY_BACKSPACE || key == InputConstants.KEY_DELETE) {
            shortcut = null;
            shortcutChanged = true;
            note = null;
            endCapture();
            return true;
        }
        Shortcut pressed = Shortcut.of(event);
        String refusal = pressed.refusal();
        if ("shortcut.needs_key".equals(refusal)) return true; // a modifier on its own: wait for the key
        if (refusal != null) {
            note = Lang.c(refusal, pressed.display());
            noteIsError = true;
            return true;
        }
        ChatActions.Action taken = InputActions.takenBy(pressed, id);
        if (taken != null) {
            note = Lang.c("shortcut.taken", pressed.display(), taken.label());
            noteIsError = true;
            return true;
        }
        shortcut = pressed;
        shortcutChanged = true;
        note = null;
        endCapture();
        return true;
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        // While a shortcut is being pressed, what it types goes nowhere.
        if (picker != null) {
            picker.charTyped(event);
            return true;
        }
        return capturing || super.charTyped(event);
    }

    private void delete(Button button) {
        if (System.currentTimeMillis() > confirmDeleteUntil) {
            confirmDeleteUntil = System.currentTimeMillis() + CONFIRM_MS;
            button.setMessage(Lang.c("action.delete.confirm"));
            return;
        }
        CustomActions.delete(id);
        back.run();
    }

    private void done() {
        if (own != null) {
            if (own.text.isBlank()) {
                note = Lang.c("action.text.empty");
                noteIsError = true;
                return;
            }
            if (isNew) ModernChatConfig.get().knownActions.add(own.id);
            CustomActions.save(own);
            if (isNew) InputActions.putInBar(own.id, InputActions.bar().size());
        }
        if (shortcutChanged) InputActions.setShortcut(id, shortcut);
        back.run();
    }

    @Override
    public void onClose() {
        back.run();
    }

    @Override
    //#if MC>=26.4
    //$$ public void extractRenderState(GuiGraphicsExtractor graphics) {
    //$$     super.extractRenderState(graphics);
    //#else
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    //#endif
        ChatActions.Action action = action();
        Component heading = own != null || action == null ? title : Lang.c("action.title.of", action.label());
        graphics.centeredText(font, heading, width / 2, TOP / 2 - font.lineHeight / 2, Chrome.TEXT);
        for (Label label : labels) graphics.text(font, label.text(), label.x(), label.y(), Chrome.TEXT, false);
        graphics.text(font, Lang.c("action.shortcut"), shortcutX, shortcutLabelY, Chrome.TEXT, false);
        if (note != null) {
            int y = noteY;
            for (var line : font.split(note, column)) {
                graphics.text(font, line, shortcutX, y, noteIsError ? Chrome.ERROR : Chrome.TEXT, false);
                y += font.lineHeight;
            }
        }
        //#if MC>=26.4
        //$$ int mouseX = graphics.mouseX(), mouseY = graphics.mouseY();
        //$$ float partialTick = graphics.partialTicks();
        //#endif
        // Command help while the command is typed; it may cover the fields under it for that time.
        if (commands != null && picker == null && getFocused() == textBox) {
            graphics.nextStratum();
            //#if MC>=26.4
            //$$ commands.extractRenderState(graphics);
            //#else
            commands.extractRenderState(graphics, mouseX, mouseY);
            //#endif
        }
        if (picker != null) {
            graphics.nextStratum();
            picker.render(graphics, mouseX, mouseY, partialTick);
        }
    }
}
