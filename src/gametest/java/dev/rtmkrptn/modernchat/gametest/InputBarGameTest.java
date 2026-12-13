package dev.rtmkrptn.modernchat.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import dev.rtmkrptn.modernchat.api.ChatActions;
import dev.rtmkrptn.modernchat.compat.Mc;
import dev.rtmkrptn.modernchat.config.CustomButton;
import dev.rtmkrptn.modernchat.config.ModernChatConfig;
import dev.rtmkrptn.modernchat.module.input.ActionScreen;
import dev.rtmkrptn.modernchat.module.input.BarLayout;
import dev.rtmkrptn.modernchat.module.input.BuiltInActions;
import dev.rtmkrptn.modernchat.module.input.CustomActions;
import dev.rtmkrptn.modernchat.module.input.InputActions;
import dev.rtmkrptn.modernchat.module.input.InputBar;
import dev.rtmkrptn.modernchat.module.input.Shortcut;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.Component;

import java.lang.reflect.Field;
import java.util.List;

/**
 * The input bar: its buttons, the shade behind "more", arranging, the player's own buttons, and
 * shortcuts. Runs with the rest; {@code MODERNCHAT_TEST=bar ./gradlew runClientGameTest} runs it alone.
 */
public class InputBarGameTest implements FabricClientGameTest {
    private int failures;

    @Override
    public void runTest(ClientGameTestContext ctx) {
        if (System.getenv("MODERNCHAT_SHOTS") != null) return;
        String only = System.getenv("MODERNCHAT_TEST");
        if (only != null && !only.equals("bar")) return;
        try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
            ctx.waitFor(mc -> mc.player != null && mc.level != null);
            ctx.waitTicks(20);
            ctx.runOnClient(mc -> {
                ModernChatConfig c = ModernChatConfig.get();
                c.chatStyle = "modern";
                c.inputBar = null;
                c.knownActions.clear();
                c.chatShortcuts.clear();
                c.customButtons.clear();
                CustomActions.sync();
            });

            step("the bar as Modern Chat sets it up");
            openChat(ctx);
            check("Modern Chat's own buttons, in order", String.join(",", BuiltInActions.EMOJI, BuiltInActions.CLIPBOARD,
                    BuiltInActions.COORDS, BuiltInActions.SETTINGS), ctx.computeOnClient(mc -> String.join(",", bar(mc).shown())));
            ctx.takeScreenshot("bar-modern");

            step("buttons that do not fit wait in the shade, in order");
            BarLayout.Fit fit = BarLayout.fit(List.of("a", "b", "c", "d"), id -> 14, 14, 0, 50);
            check("two fit beside more, two wait", "a,b|c,d", String.join(",", fit.shown()) + "|" + String.join(",", fit.overflow()));

            step("the shade, and arranging");
            ctx.clickScreenButton("More");
            ctx.waitTicks(2);
            check("More opens the shade", "true", str(ctx.computeOnClient(mc -> bar(mc).shadeOpen())));
            ctx.takeScreenshot("bar-shade-empty");
            ctx.runOnClient(mc -> {
                bar(mc).arrange();
                InputActions.takeFromBar(BuiltInActions.CLIPBOARD);
                bar(mc).build();
            });
            ctx.waitTicks(2);
            check("taken out of the bar", "false", str(ctx.computeOnClient(mc -> bar(mc).shown().contains(BuiltInActions.CLIPBOARD))));
            check("waits in the shade", "true", str(ctx.computeOnClient(mc ->
                    bar(mc).shadeActions().stream().anyMatch(a -> a.id().equals(BuiltInActions.CLIPBOARD)))));
            ctx.takeScreenshot("bar-arranging");
            ctx.runOnClient(mc -> bar(mc).addToBar(BuiltInActions.CLIPBOARD));
            check("+ puts it back at the end of the bar", BuiltInActions.CLIPBOARD, ctx.computeOnClient(mc -> bar(mc).shown().getLast()));
            ctx.runOnClient(mc -> {
                InputActions.putInBar(BuiltInActions.CLIPBOARD, 0);
                bar(mc).build();
            });
            check("dragged to the front", BuiltInActions.CLIPBOARD, ctx.computeOnClient(mc -> bar(mc).shown().getFirst()));
            key(ctx, InputConstants.PRESS, InputConstants.KEY_ESCAPE, 0);
            key(ctx, InputConstants.RELEASE, InputConstants.KEY_ESCAPE, 0);
            ctx.waitTick();
            check("Escape puts the shade away, chat stays", "false|true", ctx.computeOnClient(mc ->
                    bar(mc).shadeOpen() + "|" + (Mc.screen() instanceof ChatScreen)));
            ctx.runOnClient(mc -> {
                ModernChatConfig.get().inputBar = null;
                bar(mc).build();
            });

            step("the clipboard's shortcut runs through the keyboard, as a real key does");
            int primary = net.minecraft.client.input.InputQuirks.EDIT_SHORTCUT_KEY_MODIFIER;
            key(ctx, InputConstants.PRESS, InputConstants.KEY_V, InputConstants.MOD_SHIFT | primary);
            key(ctx, InputConstants.RELEASE, InputConstants.KEY_V, 0);
            ctx.waitTick();
            check("Ctrl/Cmd+Shift+V opens the clipboard", "true", str(ctx.computeOnClient(mc ->
                    dev.rtmkrptn.modernchat.chat.ClipboardPopup.current() != null)));
            closeScreen(ctx);

            step("an own button, run by its shortcut");
            String id = ctx.computeOnClient(mc -> {
                CustomButton b = CustomActions.create();
                b.label = "Hello";
                b.icon = "👋";
                b.text = "from the button";
                ModernChatConfig.get().knownActions.add(b.id);
                CustomActions.save(b);
                InputActions.putInBar(b.id, 0);
                InputActions.setShortcut(b.id, new Shortcut(InputConstants.KEY_K, false, true, false));
                return b.id;
            });
            openChat(ctx);
            check("in the bar", id, ctx.computeOnClient(mc -> bar(mc).shown().getFirst()));
            ctx.takeScreenshot("bar-own-button");
            ctx.getInput().typeChars("draft ");
            // Held as a real key is: the dispatcher asks whether it is still down.
            ctx.getInput().holdKey(InputConstants.KEY_K);
            key(ctx, InputConstants.PRESS, InputConstants.KEY_K, InputConstants.MOD_ALT);
            chr(ctx, '˚');
            key(ctx, InputConstants.REPEAT, InputConstants.KEY_K, InputConstants.MOD_ALT);
            chr(ctx, '˚');
            ctx.waitTicks(5);
            check("sent once, though the key repeated", "1", str(ctx.computeOnClient(mc -> count(mc, "from the button"))));
            check("the draft stays, without the key's character", "draft ", ctx.computeOnClient(mc -> input(mc).getValue()));
            ctx.getInput().releaseKey(InputConstants.KEY_K);
            ctx.getInput().typeChars("k");
            check("once let go, the key types again", "draft k", ctx.computeOnClient(mc -> input(mc).getValue()));

            step("a key that ran a shortcut does not reach the game when chat closes");
            ctx.runOnClient(mc -> {
                input(mc).setValue("");
                InputActions.setShortcut(id, new Shortcut(InputConstants.KEY_E, false, true, false));
            });
            ctx.getInput().holdKey(InputConstants.KEY_E);
            key(ctx, InputConstants.PRESS, InputConstants.KEY_E, InputConstants.MOD_ALT);
            ctx.waitTick();
            check("sent without a draft: chat closes", "true", str(ctx.computeOnClient(mc -> Mc.screen() == null)));
            key(ctx, InputConstants.REPEAT, InputConstants.KEY_E, InputConstants.MOD_ALT);
            ctx.waitTicks(3);
            check("the held E does not open the inventory", "true", str(ctx.computeOnClient(mc -> Mc.screen() == null)));
            ctx.getInput().releaseKey(InputConstants.KEY_E);
            ctx.waitTick();

            step("shortcuts that would break typing, or clash, are refused");
            check("Ctrl/Cmd+A is the text box's", "shortcut.editing", String.valueOf(new Shortcut(InputConstants.KEY_A, true, false, false).refusal()));
            check("a plain letter types", "shortcut.needs_modifier", String.valueOf(new Shortcut(InputConstants.KEY_K, false, false, false).refusal()));
            check("Alt+Left moves by words", "shortcut.editing", String.valueOf(new Shortcut(InputConstants.KEY_LEFT, false, true, false).refusal()));
            check("Ctrl/Cmd+Shift+V is free for the clipboard", "null", String.valueOf(new Shortcut(InputConstants.KEY_V, true, false, true).refusal()));
            check("and taken by it", BuiltInActions.CLIPBOARD, ctx.computeOnClient(mc ->
                    InputActions.takenBy(new Shortcut(InputConstants.KEY_V, true, false, true), id).id()));

            step("a button's settings");
            ctx.setScreen(() -> new ActionScreen(id, () -> Mc.setScreen(null)));
            ctx.waitTicks(3);
            ctx.takeScreenshot("bar-button-settings");
            ctx.runOnClient(mc -> field(mc, NAME).setValue("A very long name for one small button"));
            check("a name is cut to what its tile shows whole", "true", str(ctx.computeOnClient(mc ->
                    mc.font.width(field(mc, NAME).getValue()) <= dev.rtmkrptn.modernchat.design.Design.current().buttonNameWidth()
                            && !field(mc, NAME).getValue().isEmpty())));
            ctx.runOnClient(mc -> field(mc, ICON).setValue("AB"));
            check("a second letter takes the icon's place", "B", ctx.computeOnClient(mc -> field(mc, ICON).getValue()));
            String family = "\uD83D\uDC68\u200D\uD83D\uDC69\u200D\uD83D\uDC67";
            ctx.runOnClient(mc -> field(mc, ICON).setValue(family));
            check("an emoji made of several is one icon", family, ctx.computeOnClient(mc -> field(mc, ICON).getValue()));
            ctx.runOnClient(mc -> {
                EditBox text = field(mc, TEXT);
                Mc.screen().setFocused(text);
                text.setValue("/hel");
            });
            ctx.waitTicks(10);
            check("a command gets the same help as in chat", "true", str(ctx.computeOnClient(mc ->
                    ((net.minecraft.client.gui.components.CommandSuggestions) field(ActionScreen.class, "commands", Mc.screen())).isVisible())));
            ctx.takeScreenshot("bar-button-command-help");
            ctx.runOnClient(mc -> Mc.screen().children().stream()
                    // The button that opens the picker shows a face, not words: it sits beside the icon field.
                    .filter(c -> c instanceof net.minecraft.client.gui.components.Button b && b.getY() == field(mc, ICON).getY())
                    .map(c -> (net.minecraft.client.gui.components.Button) c).findFirst().orElseThrow().onPress(
                            Mc.keyEvent(InputConstants.KEY_RETURN, 0, 0)));
            ctx.waitTicks(3);
            check("the emoji button opens the picker", "true", str(ctx.computeOnClient(mc ->
                    dev.rtmkrptn.modernchat.chat.EmojiPopup.current() != null)));
            ctx.takeScreenshot("bar-button-emoji-picker");
            ctx.runOnClient(mc -> dev.rtmkrptn.modernchat.chat.EmojiPopup.current().pickFirstEmoji());
            ctx.waitTick();
            check("a picked emoji becomes the icon, and the picker closes", "true|true", ctx.computeOnClient(mc ->
                    !field(mc, ICON).getValue().equals(family) + "|" + (dev.rtmkrptn.modernchat.chat.EmojiPopup.current() == null)));
            closeScreen(ctx);

            step("another mod's button that asks for the bar goes in front, once");
            ctx.runOnClient(mc -> ChatActions.register(new Ping()));
            openChat(ctx);
            check("in front", "test:ping", ctx.computeOnClient(mc -> bar(mc).shown().getFirst()));
            ctx.runOnClient(mc -> {
                InputActions.takeFromBar("test:ping");
                bar(mc).build();
            });
            closeScreen(ctx);
            openChat(ctx);
            check("taken out, it stays out", "false", str(ctx.computeOnClient(mc -> bar(mc).shown().contains("test:ping"))));

            step("the other styles");
            ctx.runOnClient(mc -> ModernChatConfig.get().chatStyle = "messenger");
            closeScreen(ctx);
            openChat(ctx);
            ctx.runOnClient(mc -> bar(mc).arrange());
            ctx.waitTicks(2);
            ctx.takeScreenshot("bar-messenger-arranging");
            ctx.runOnClient(mc -> ModernChatConfig.get().chatStyle = "classic");
            closeScreen(ctx);
            openChat(ctx);
            ctx.runOnClient(mc -> bar(mc).arrange());
            ctx.waitTicks(2);
            ctx.takeScreenshot("bar-classic-arranging");
            closeScreen(ctx);

            ctx.runOnClient(mc -> {
                ChatActions.unregister("test:ping");
                CustomActions.delete(id);
                ModernChatConfig c = ModernChatConfig.get();
                c.chatStyle = "modern";
                c.inputBar = null;
                c.chatShortcuts.clear();
                ModernChatConfig.save();
            });
        }
        System.out.println("[Input bar gametest] " + (failures == 0 ? "ALL CHECKS PASSED" : failures + " CHECK(S) FAILED"));
        if (failures > 0) throw new AssertionError(failures + " input bar check(s) failed; see log");
    }

    /** Another mod's button, as a mod would register it. */
    private record Ping() implements ChatActions.Action {
        @Override
        public String id() {
            return "test:ping";
        }

        @Override
        public Component label() {
            return Component.literal("Ping");
        }

        @Override
        public ChatActions.Icon icon() {
            return new ChatActions.Icon.Glyph("P");
        }

        @Override
        public void run(ChatActions.Host host) {
            host.insert("ping");
        }

        @Override
        public boolean inBarByDefault() {
            return true;
        }
    }

    private void check(String name, String want, String got) {
        boolean ok = want.equals(got);
        if (!ok) failures++;
        System.out.println("[Input bar gametest] " + (ok ? "ok   " : "FAIL ") + name + (ok ? "" : " — want <" + want + "> got <" + got + ">"));
    }

    private static String str(Object value) {
        return String.valueOf(value);
    }

    private static void step(String name) {
        System.out.println("[Input bar gametest] == " + name);
    }

    /** A key event through the game's keyboard handler, as a real keyboard sends it, modifiers included. */
    private static void key(ClientGameTestContext ctx, int action, int key, int modifiers) {
        ctx.runOnClient(mc -> Keyboard.key(mc, action, Mc.keyEvent(key, 0, modifiers)));
    }

    private static void chr(ClientGameTestContext ctx, int codepoint) {
        ctx.runOnClient(mc -> Keyboard.chr(mc, codepoint));
    }

    private static InputBar bar(Minecraft mc) {
        return ((InputBar.Holder) Mc.screen()).modernchat$inputBar();
    }

    /** The settings screen's text fields, in order. */
    private static final int TEXT = 0, NAME = 1, ICON = 2;

    /** The settings screen's n-th text field. */
    private static EditBox field(Minecraft mc, int n) {
        return (EditBox) Mc.screen().children().stream().filter(c -> c instanceof EditBox).skip(n).findFirst().orElseThrow();
    }

    private static Object field(Class<?> owner, String name, Object target) {
        try {
            Field f = owner.getDeclaredField(name);
            f.setAccessible(true);
            return f.get(target);
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
    }

    private static EditBox input(Minecraft mc) {
        return (EditBox) ((ChatScreen) Mc.screen()).children().stream().filter(c -> c instanceof EditBox).findFirst().orElseThrow();
    }

    @SuppressWarnings("unchecked")
    private static int count(Minecraft mc, String needle) {
        try {
            Field f = ChatComponent.class.getDeclaredField("allMessages");
            f.setAccessible(true);
            int n = 0;
            for (GuiMessage m : (List<GuiMessage>) f.get(Mc.chat())) if (m.content().getString().contains(needle)) n++;
            return n;
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
    }

    private static void openChat(ClientGameTestContext ctx) {
        ctx.setScreen(() -> new ChatScreen("", false));
        ctx.waitForScreen(ChatScreen.class);
        ctx.waitTick();
    }

    private static void closeScreen(ClientGameTestContext ctx) {
        ctx.setScreen(() -> null);
        ctx.waitTick();
    }
}
