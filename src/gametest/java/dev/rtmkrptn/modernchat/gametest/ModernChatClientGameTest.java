package dev.rtmkrptn.modernchat.gametest;

import dev.rtmkrptn.modernchat.design.Design;

import com.mojang.blaze3d.platform.InputConstants;
import dev.rtmkrptn.modernchat.chat.ChatMessages;
import dev.rtmkrptn.modernchat.clipboard.ClipboardHistory;
import dev.rtmkrptn.modernchat.config.ModernChatConfig;
import dev.rtmkrptn.modernchat.media.MediaLinks;
import dev.rtmkrptn.modernchat.media.MediaRef;
import dev.rtmkrptn.modernchat.render.ChatRenderState;
import dev.rtmkrptn.modernchat.render.MediaSpacer;
import dev.rtmkrptn.modernchat.chat.ClipboardPopup;
import dev.rtmkrptn.modernchat.screen.SettingsScreen;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.client.input.InputQuirks;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Drives a real client through every Modern Chat feature. Run with {@code ./gradlew runClientGameTest}.
 * Screenshots land in {@code build/run/clientGameTest/screenshots}.
 */
public class ModernChatClientGameTest implements FabricClientGameTest {
    private static final String PNG_URL = "https://upload.wikimedia.org/wikipedia/commons/4/47/PNG_transparency_demonstration_1.png";
    private static final String GIF_URL = "https://upload.wikimedia.org/wikipedia/commons/2/2c/Rotating_earth_%28large%29.gif";
    private static final String PAGE_URL = "https://en.wikipedia.org/wiki/Cat";
    private static final int LOAD_TIMEOUT_TICKS = 20 * 60;

    @Override
    public void runTest(ClientGameTestContext ctx) {
        if (System.getenv("MODERNCHAT_SHOTS") != null) return; // taking the Modrinth screenshots instead (ModrinthShots)
        // MODERNCHAT_TEST=bar runs only that part (InputBarGameTest).
        if (System.getenv("MODERNCHAT_TEST") != null) return;
        net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave save;
        try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
            save = sp.getWorldSave();
            ctx.waitFor(mc -> mc.player != null && mc.level != null);
            ctx.waitTicks(40);

            step("Enter with the :emoji list open sends the highlighted emoji");
            openChat(ctx);
            ctx.getInput().typeChars("gg :fir");
            ctx.waitTick();
            ctx.getInput().pressKey(InputConstants.KEY_TAB);
            ctx.waitTick();
            check("Tab does not insert from the list", "gg :fir", inputValue(ctx));
            ctx.getInput().pressKey(InputConstants.KEY_RETURN);
            GuiMessage fire = waitForMessage(ctx, "Player0 gg ");
            check("sent the emoji, not the :code", "false", Boolean.toString(fire.content().getString().contains(":fir")));

            step("coordinate sharing");
            openChat(ctx);
            ctx.getInput().typeChars("I am at :coords:");
            ctx.getInput().pressKey(InputConstants.KEY_RETURN);
            waitForMessage(ctx, "in the Overworld");

            step("coordinates withheld under reduced_debug_info");
            sp.getServer().runCommand("gamerule reduced_debug_info true");
            ctx.waitFor(mc -> mc.player.isReducedDebugInfo());
            openChat(ctx);
            ctx.getInput().typeChars("where :here:");
            ctx.getInput().pressKey(InputConstants.KEY_RETURN);
            waitForMessage(ctx, "Coordinate sharing is off");
            waitForMessage(ctx, "where :here:");
            sp.getServer().runCommand("gamerule reduced_debug_info false");
            ctx.waitFor(mc -> !mc.player.isReducedDebugInfo());

            ctx.runOnClient(mc -> ModernChatConfig.get().antiSpamRepeats = 0); // tested on its own below
            step("a link that is not a picture stays as text, quietly");
            ctx.runOnClient(mc -> ModernChatConfig.get().webPreviewMode = "inline"); // default is hover
            int before = ctx.computeOnClient(mc -> messages(mc).size());
            sendChat(ctx, "read https://example.com/article");
            GuiMessage plain = waitForMessage(ctx, "example.com/article");
            MediaRef page = MediaLinks.refsIn(plain.content()).get(0);
            ctx.waitFor(mc -> page.state() == MediaRef.State.FAILED || page.state() == MediaRef.State.READY, LOAD_TIMEOUT_TICKS);
            check("non-picture link not loaded", "FAILED", page.state().toString());
            check("its link text still shows", "true", Boolean.toString(visibleText(ctx, plain).contains("example.com/article")));
            check("no error message in chat", "1", Integer.toString(ctx.computeOnClient(mc -> messages(mc).size()) - before));

            step("PNG from a direct link shows straight away, in place of the link");
            sendChat(ctx, "png " + PNG_URL);
            GuiMessage pngMessage = waitForMessage(ctx, "PNG_transparency");
            MediaRef png = MediaLinks.refsIn(pngMessage.content()).get(0);
            ctx.waitFor(mc -> png.state() == MediaRef.State.READY || png.state() == MediaRef.State.FAILED, LOAD_TIMEOUT_TICKS);
            check("PNG loaded without a click", "READY", png.state() + (png.error() != null ? " (" + png.error() + ")" : ""));
            check("PNG spacer lines present", "true", Boolean.toString(spacerCount(ctx, png) > 0));
            check("link text hidden", "false", Boolean.toString(visibleText(ctx, pngMessage).contains("upload.wikimedia.org")));
            check("message text kept", "true", Boolean.toString(visibleText(ctx, pngMessage).contains("png")));
            openChat(ctx);
            ctx.waitTicks(3);
            ctx.takeScreenshot("modernchat-png-in-place-of-link");
            closeScreen(ctx);

            step("GIF: decode, upload, animate");
            sendChat(ctx, "gif " + GIF_URL);
            MediaRef gif = MediaLinks.refsIn(waitForMessage(ctx, "Rotating_earth").content()).get(0);
            ctx.waitFor(mc -> gif.state() == MediaRef.State.READY || gif.state() == MediaRef.State.FAILED, LOAD_TIMEOUT_TICKS);
            check("GIF loaded", "READY", gif.state() + (gif.error() != null ? " (" + gif.error() + ")" : ""));
            check("GIF is animated", "true", Boolean.toString(gif.animated()));
            ctx.waitTicks(5);
            ctx.takeScreenshot("modernchat-gif-a");
            ctx.waitTicks(7);
            ctx.takeScreenshot("modernchat-gif-b");
            sendChat(ctx, GIF_URL);
            ctx.waitTicks(5);
            openChat(ctx);
            ctx.waitTicks(2);
            ctx.takeScreenshot("modernchat-gif-only");
            // Messenger: the time sits on the picture's corner, over it, not hidden under it.
            String gifStyle = ctx.computeOnClient(mc -> ModernChatConfig.get().chatStyle);
            // Not grouped, so every bubble shows its time (a run leaves out a repeated minute).
            ctx.runOnClient(mc -> {
                ModernChatConfig.get().chatStyle = "messenger";
                ModernChatConfig.get().groupWindowSeconds = 0;
                ChatMessages.restyleAll();
            });
            ctx.waitTicks(3);
            ctx.takeScreenshot("modernchat-gif-messenger-time");
            ctx.runOnClient(mc -> {
                ModernChatConfig.get().chatStyle = gifStyle;
                ModernChatConfig.get().groupWindowSeconds = 60;
                ChatMessages.restyleAll();
            });
            ctx.waitTicks(2);
            ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
            ctx.waitTick();
            ctx.waitTicks(2);
            ctx.takeScreenshot("modernchat-gif-closed-chat");

            step("a web page link shows its preview picture under the link");
            check("web previews default to hover", "hover", new ModernChatConfig().webPreviewMode);
            ctx.runOnClient(mc -> { ModernChatConfig.get().webPreviewMode = "inline"; MediaLinks.onModeChanged(); });
            sendChat(ctx, "wiki " + PAGE_URL);
            GuiMessage wikiMessage = waitForMessage(ctx, "wiki/Cat");
            MediaRef wiki = MediaLinks.refsIn(wikiMessage.content()).get(0);
            ctx.waitFor(mc -> wiki.state() == MediaRef.State.READY || wiki.state() == MediaRef.State.FAILED, LOAD_TIMEOUT_TICKS);
            check("page preview loaded", "READY", wiki.state() + (wiki.error() != null ? " (" + wiki.error() + ")" : ""));
            check("page preview flagged", "true", Boolean.toString(wiki.fromPage()));
            check("page card replaces the link text", "false", Boolean.toString(visibleText(ctx, wikiMessage).contains("wikipedia.org")));
            check("page card has the title", "true", Boolean.toString(wiki.page() != null && wiki.page().title() != null
                    && wiki.page().title().contains("Cat")));
            closeScreen(ctx);

            step("clicking the picture opens the link");
            openChat(ctx);
            int[] spot = findLinkSpot(ctx, GIF_URL);
            ctx.getInput().setCursorPos(spot[0], spot[1]);
            ctx.waitTicks(3);
            ctx.takeScreenshot("modernchat-hover-picture");
            ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            ctx.waitForScreen(ConfirmLinkScreen.class);
            check("link confirm screen shows the GIF url", "true",
                    Boolean.toString(ctx.computeOnClient(mc -> dev.rtmkrptn.modernchat.compat.Mc.screen().getNarrationMessage().getString()).contains("Rotating_earth")));
            ctx.takeScreenshot("modernchat-open-link");
            closeScreen(ctx);

            step("a YouTube link shows the video's thumbnail under the link");
            for (String yt : List.of("https://www.youtube.com/watch?v=dQw4w9WgXcQ&t=10", "https://youtu.be/jNQXAC9IVRw")) {
                sendChat(ctx, "video " + yt);
                GuiMessage ytMessage = waitForMessage(ctx, yt.substring(8, 20));
                MediaRef ytRef = MediaLinks.refsIn(ytMessage.content()).get(0);
                ctx.waitFor(mc -> ytRef.state() == MediaRef.State.READY || ytRef.state() == MediaRef.State.FAILED, LOAD_TIMEOUT_TICKS);
                check(yt + ": thumbnail loaded", "READY", ytRef.state() + (ytRef.error() != null ? " (" + ytRef.error() + ")" : ""));
                check(yt + ": card replaces the link text", "true|false", ytRef.fromPage() + "|" + visibleText(ctx, ytMessage).contains(yt.substring(8, 20)));
                check(yt + ": card has the video title", "YouTube|true", (ytRef.page() == null ? "null" : ytRef.page().site())
                        + "|" + (ytRef.page() != null && ytRef.page().title() != null));
            }
            String lookNow = ctx.computeOnClient(mc -> dev.rtmkrptn.modernchat.design.Design.current().look().name().toLowerCase(java.util.Locale.ROOT));
            for (String style : List.of("classic", "modern", "messenger")) {
                ctx.runOnClient(mc -> dev.rtmkrptn.modernchat.chat.ChatMessages.setLook(style));
                openChat(ctx);
                ctx.waitTicks(3);
                ctx.takeScreenshot("modernchat-link-card-" + style);
                closeScreen(ctx);
            }
            ctx.runOnClient(mc -> dev.rtmkrptn.modernchat.chat.ChatMessages.setLook(lookNow));

            step("link previews off, then on hover");
            ctx.runOnClient(mc -> { ModernChatConfig.get().webPreviewMode = "off"; MediaLinks.onModeChanged(); });
            GuiMessage lastYt = waitForMessage(ctx, "youtu.be");
            check("off: no card under the link", "0", String.valueOf(MediaLinks.refsIn(lastYt.content()).size()));
            ctx.runOnClient(mc -> { ModernChatConfig.get().webPreviewMode = "hover"; MediaLinks.onModeChanged(); });
            openChat(ctx);
            ctx.waitTicks(2);
            float[] ytAt = ctx.computeOnClient(mc -> {
                List<GuiMessage.Line> all = chatLines(mc);
                for (GuiMessage.Line l : all) {
                    int i = lineText(l).indexOf("youtu.be");
                    if (i >= 0) return dev.rtmkrptn.modernchat.chat.ChatSelection.screenPoint(l, i + 2);
                }
                return null;
            });
            check("hover: link found", "true", Boolean.toString(ytAt != null));
            if (ytAt != null) {
                double px = ctx.computeOnClient(mc -> mc.getWindow().getScreenWidth() / (double) mc.getWindow().getGuiScaledWidth());
                ctx.getInput().setCursorPos((ytAt[0] + 1) * px, (ytAt[1] + 4) * px);
                ctx.waitFor(mc -> dev.rtmkrptn.modernchat.chat.MediaPreview.shown() != null, LOAD_TIMEOUT_TICKS);
                ctx.waitTicks(2);
                check("hover: the card pops up", "https://youtu.be/jNQXAC9IVRw",
                        ctx.computeOnClient(mc -> String.valueOf(dev.rtmkrptn.modernchat.chat.MediaPreview.shown())));
                ctx.takeScreenshot("modernchat-link-card-hover");
            }
            ctx.getInput().setCursorPos(0, 0);
            closeScreen(ctx);
            ctx.runOnClient(mc -> { ModernChatConfig.get().webPreviewMode = "inline"; MediaLinks.onModeChanged(); });

            step("picture mode \"link only\": the link stays and nothing loads");
            ctx.runOnClient(mc -> { ModernChatConfig.get().mediaMode = "link"; MediaLinks.onModeChanged(); });
            sendChat(ctx, "look https://example.com/cat.png");
            GuiMessage linkOnly = waitForMessage(ctx, "example.com/cat.png");
            check("link kept, no pictures", "true|0", visibleText(ctx, linkOnly).contains("example.com/cat.png") + "|"
                    + MediaLinks.refsIn(linkOnly.content()).size());
            closeScreen(ctx);

            step("picture mode \"on hover\": the link stays; pointing at it shows a preview");
            ctx.runOnClient(mc -> { ModernChatConfig.get().mediaMode = "hover"; MediaLinks.onModeChanged(); });
            sendChat(ctx, "hover " + PNG_URL);
            GuiMessage hovered = waitForMessage(ctx, "hover https://upload");
            check("link kept, no inline picture", "true|0", visibleText(ctx, hovered).contains("upload.wikimedia.org") + "|"
                    + MediaLinks.refsIn(hovered.content()).size());
            String lookBefore = ctx.computeOnClient(mc -> dev.rtmkrptn.modernchat.design.Design.current().look().name().toLowerCase(java.util.Locale.ROOT));
            for (String style : List.of("classic", "modern", "messenger")) {
                ctx.runOnClient(mc -> dev.rtmkrptn.modernchat.chat.ChatMessages.setLook(style));
                ctx.getInput().setCursorPos(0, 0);
                openChat(ctx);
                ctx.waitTicks(2);
                float[] at = ctx.computeOnClient(mc -> {
                    for (GuiMessage.Line l : chatLines(mc)) {
                        int i = lineText(l).indexOf("upload.wiki");
                        if (i >= 0) return dev.rtmkrptn.modernchat.chat.ChatSelection.screenPoint(l, i + 3);
                    }
                    return null;
                });
                check(style + ": link found on screen", "true", Boolean.toString(at != null));
                if (at == null) continue;
                double px = ctx.computeOnClient(mc -> mc.getWindow().getScreenWidth() / (double) mc.getWindow().getGuiScaledWidth());
                ctx.getInput().setCursorPos((at[0] + 1) * px, (at[1] + 4) * px);
                ctx.waitFor(mc -> dev.rtmkrptn.modernchat.chat.MediaPreview.shown() != null
                        && dev.rtmkrptn.modernchat.media.MediaRegistry.register(java.net.URI.create(PNG_URL)).state() == MediaRef.State.READY,
                        LOAD_TIMEOUT_TICKS);
                ctx.waitTicks(2);
                check(style + ": preview shows the hovered link", PNG_URL, ctx.computeOnClient(mc -> String.valueOf(
                        dev.rtmkrptn.modernchat.chat.MediaPreview.shown())));
                ctx.takeScreenshot("modernchat-hover-preview-" + style);
                closeScreen(ctx);
            }
            ctx.runOnClient(mc -> dev.rtmkrptn.modernchat.chat.ChatMessages.setLook(lookBefore));
            step("switching back to \"in chat\" turns earlier links into pictures too");
            ctx.runOnClient(mc -> { ModernChatConfig.get().mediaMode = "inline"; MediaLinks.onModeChanged(); });
            ctx.waitFor(mc -> !MediaLinks.refsIn(hovered.content()).isEmpty()
                    && MediaLinks.refsIn(hovered.content()).get(0).state() == MediaRef.State.READY, LOAD_TIMEOUT_TICKS);
            ctx.waitTicks(2);
            check("earlier hover-mode link now shows its picture", "false",
                    Boolean.toString(visibleText(ctx, hovered).contains("upload.wikimedia.org")));
            openChat(ctx);
            ctx.waitTicks(3);
            ctx.takeScreenshot("modernchat-mode-switched-inline");
            closeScreen(ctx);

            step("modern chat look: grouping and spacing");
            sendChat(ctx, "hey, anyone up for a nether trip?");
            GuiMessage styled = waitForMessage(ctx, "nether trip");
            check("name without angle brackets", "Player0 hey, anyone up for a nether trip?", styled.content().getString());
            check("sender known for the head", "true",
                    Boolean.toString(ChatMessages.meta(styled.content()) != null && ChatMessages.meta(styled.content()).headed()));
            // Grouping is chained: each message must follow the one before within the window.
            // Window 2 s here: A, B 1 s later (joins), C 3 s after B (new card).
            ctx.runOnClient(mc -> dev.rtmkrptn.modernchat.config.ModernChatConfig.get().groupWindowSeconds = 2);
            fakePlayerMessage(ctx, "Steve", "message A");
            ctx.waitTicks(20);
            fakePlayerMessage(ctx, "Steve", "message B");
            ctx.waitTicks(60);
            fakePlayerMessage(ctx, "Steve", "message C");
            GuiMessage msgB = waitForMessage(ctx, "message B");
            GuiMessage msgC = waitForMessage(ctx, "message C");
            check("B, 1 s after A, joins A's card", "true", Boolean.toString(ChatMessages.meta(msgB.content()).stacked()));
            check("C, 3 s after B, starts a new card", "false", Boolean.toString(ChatMessages.meta(msgC.content()).stacked()));
            ctx.runOnClient(mc -> dev.rtmkrptn.modernchat.config.ModernChatConfig.get().groupWindowSeconds = 60);

            fakePlayerMessage(ctx, "Alex", "sure, give me 5 min");
            fakePlayerMessage(ctx, "Alex", "grabbing my diamond pick");
            fakePlayerMessage(ctx, "Alex", "and a stack of cobble for the bridge over the lava lake");
            // Spam of identical messages: each must keep its own place in the card.
            for (String spam : new String[]{"g", "g", "g", "y", "y", "yep"}) fakePlayerMessage(ctx, "Alex", spam);
            check("identical messages stay separate", "true", Boolean.toString(ctx.computeOnClient(mc -> {
                List<?> all = (List<?>) field(ChatComponent.class, "allMessages", dev.rtmkrptn.modernchat.compat.Mc.chat());
                java.util.Set<Integer> indexes = new java.util.HashSet<>();
                for (Object o : all) {
                    GuiMessage m = (GuiMessage) o;
                    if (m.content().getString().endsWith(" g") || m.content().getString().equals("g")) {
                        ChatMessages.Meta meta = ChatMessages.meta(m.content());
                        if (meta != null) indexes.add(meta.index());
                    }
                }
                return indexes.size() == 3;
            })));

            GuiMessage alexSecond = waitForMessage(ctx, "diamond pick");
            check("second message from Alex stacks", "true", Boolean.toString(ChatMessages.meta(alexSecond.content()).stacked()));
            check("stacked message laid out without the name", "false",
                    Boolean.toString(visibleText(ctx, alexSecond).contains("Alex")));
            GuiMessage alexFirst = waitForMessage(ctx, "give me 5 min");
            check("a card's messages fade together",
                    Integer.toString(dev.rtmkrptn.modernchat.chat.MessageLife.lastArrival(alexSecond)),
                    Integer.toString(dev.rtmkrptn.modernchat.chat.MessageLife.lastArrival(alexFirst)));
            ctx.runOnClient(mc -> dev.rtmkrptn.modernchat.config.ModernChatConfig.get().fadeByGroup = false);
            check("fading by message when the option is off", Integer.toString(alexFirst.addedTime()),
                    Integer.toString(dev.rtmkrptn.modernchat.chat.MessageLife.lastArrival(alexFirst)));
            ctx.runOnClient(mc -> dev.rtmkrptn.modernchat.config.ModernChatConfig.get().fadeByGroup = true);
            check("same minute as the bubble above hides the time",
                    Boolean.toString(ChatMessages.meta(alexFirst.content()).time().equals(ChatMessages.meta(alexSecond.content()).time())),
                    Boolean.toString(ChatMessages.meta(alexSecond.content()).sameMinuteAsAbove()));
            check("keep-last option keeps the newest message fresh", "true", ctx.computeOnClient(mc -> {
                dev.rtmkrptn.modernchat.config.ModernChatConfig.get().keepLastMessages = 1;
                GuiMessage newest = ((dev.rtmkrptn.modernchat.mixin.ChatComponentAccessor) dev.rtmkrptn.modernchat.compat.Mc.chat()).modernchat$allMessages().getFirst();
                boolean fresh = dev.rtmkrptn.modernchat.chat.MessageLife.kept(newest)
                        && dev.rtmkrptn.modernchat.chat.MessageLife.inClosedChat(newest);
                dev.rtmkrptn.modernchat.config.ModernChatConfig.get().keepLastMessages = 0;
                return Boolean.toString(fresh);
            }));
            sendChat(ctx, "bring food and a fire res potion, the fortress is a long way from the portal and the ghasts are everywhere around there");
            GuiMessage longOne = waitForMessage(ctx, "fire res potion");
            check("new sender does not stack", "false", Boolean.toString(ChatMessages.meta(longOne.content()).stacked()));
            sendChat(ctx, "see you there");
            waitForMessage(ctx, "see you there");
            closeScreen(ctx);
            ctx.waitTicks(3);
            ctx.takeScreenshot("modernchat-modern-closed");
            openChat(ctx);
            ctx.waitTicks(3);
            ctx.takeScreenshot("modernchat-modern-open");

            step("drag across chat text selects it, Cmd/Ctrl+C copies");
            dragCopy(ctx, "see you there", "modern", false);
            dragCopy(ctx, "see you there", "modern", true);
            for (String look : new String[]{"messenger", "classic"}) {
                ctx.runOnClient(mc -> dev.rtmkrptn.modernchat.chat.ChatMessages.setLook(look));
                ctx.waitTicks(3);
                dragCopy(ctx, "see you there", look, false);
                dragCopy(ctx, "see you there", look, true);
            }
            ctx.runOnClient(mc -> dev.rtmkrptn.modernchat.chat.ChatMessages.setLook("modern"));
            ctx.waitTicks(2);
            // A selection across a wrapped message copies it as the one line it was sent as.
            String whole = ctx.computeOnClient(mc -> {
                List<GuiMessage.Line> lines = chatLines(mc);
                GuiMessage.Line first = null;
                GuiMessage.Line last = null;
                for (GuiMessage.Line l : lines) {
                    if (!l.parent().content().getString().contains("fire res potion")) continue;
                    if (last == null) last = l; // newest first: the message's bottom line comes first
                    first = l;
                }
                dev.rtmkrptn.modernchat.chat.ChatSelection.select(first, 0, last, lineText(last).length());
                String text = dev.rtmkrptn.modernchat.chat.ChatSelection.text();
                dev.rtmkrptn.modernchat.chat.ChatSelection.clear();
                return text;
            });
            check("the sender's name is left out", "bring food", whole.length() >= 10 ? whole.substring(0, 10) : whole);
            check("wrapped lines join back up", "true",
                    Boolean.toString(whole.endsWith("bring food and a fire res potion, the fortress is a long way from the portal and the ghasts are everywhere around there")));
            ctx.runOnClient(mc -> dev.rtmkrptn.modernchat.compat.Mc.chat().scrollChat(10_000));
            ctx.waitTicks(2);
            check("can scroll up to the very first line", "true", Boolean.toString(ctx.computeOnClient(mc -> {
                List<?> lines = (List<?>) field(ChatComponent.class, "trimmedMessages", dev.rtmkrptn.modernchat.compat.Mc.chat());
                int pos = (int) field(ChatComponent.class, "chatScrollbarPos", dev.rtmkrptn.modernchat.compat.Mc.chat());
                return pos > lines.size() - dev.rtmkrptn.modernchat.compat.Mc.chat().getLinesPerPage();
            })));
            ctx.takeScreenshot("modernchat-modern-scrolled-top");
            // Part-way, smooth: lines cut at the top and bottom edges of the chat area.
            ctx.runOnClient(mc -> {
                dev.rtmkrptn.modernchat.compat.Mc.chat().resetChatScroll();
                dev.rtmkrptn.modernchat.chat.SmoothScroll.scrollBy(45);
            });
            ctx.waitTicks(20);
            check("smooth scroll lands on the pixel", "45.0",
                    ctx.computeOnClient(mc -> String.valueOf(dev.rtmkrptn.modernchat.chat.SmoothScroll.current())));
            ctx.takeScreenshot("modernchat-modern-scrolled-mid");
            // One wheel notch moves a fixed 3 lines' worth of pixels, not 7 lines or a whole message.
            ctx.runOnClient(mc -> {
                dev.rtmkrptn.modernchat.compat.Mc.chat().resetChatScroll();
                dev.rtmkrptn.modernchat.compat.Mc.screen().mouseScrolled(100, 100, 0, 1);
            });
            ctx.waitTicks(20);
            check("one wheel notch scrolls 27 px", "27.0",
                    ctx.computeOnClient(mc -> String.valueOf(dev.rtmkrptn.modernchat.chat.SmoothScroll.current())));
            ctx.runOnClient(mc -> dev.rtmkrptn.modernchat.compat.Mc.chat().resetChatScroll());
            closeScreen(ctx);

            step("chat toolbar and emoji popup");
            openChat(ctx);
            ctx.getInput().typeChars("hi :smi");
            ctx.waitTicks(2);
            ctx.takeScreenshot("modernchat-toolbar-popup");
            ctx.getInput().pressKey(InputConstants.KEY_DOWN);
            ctx.waitTick();
            ctx.takeScreenshot("modernchat-toolbar-popup-down");
            ctx.getInput().pressKey(InputConstants.KEY_RETURN);
            GuiMessage smile = waitForMessage(ctx, "Player0 hi ");
            check("arrow + Enter sends the 2nd suggestion", "false", Boolean.toString(smile.content().getString().contains(":smi")));
            check("2nd suggestion is the one sent", "true", Boolean.toString(ctx.computeOnClient(mc ->
                    dev.rtmkrptn.modernchat.compat.Mc.chat().getRecentChat().getLast().equals("hi \uD83D\uDE03"))));
            openChat(ctx);
            ctx.runOnClient(mc -> ((ChatScreen) dev.rtmkrptn.modernchat.compat.Mc.screen()).children().stream()
                    .filter(c -> c instanceof net.minecraft.client.gui.components.EditBox).findFirst()
                    .ifPresent(c -> ((net.minecraft.client.gui.components.EditBox) c).setValue("hi \uD83D\uDE03")));

            step("emoji picker from the toolbar");
            ctx.clickScreenButton("Emoji");
            ctx.waitTicks(3);
            check("emoji button opens the picker popup", "true",
                    ctx.computeOnClient(mc -> String.valueOf(dev.rtmkrptn.modernchat.chat.EmojiPopup.current() != null)));
            ctx.takeScreenshot("modernchat-emoji-picker");
            ctx.getInput().typeChars("fire");
            ctx.waitTicks(3);
            ctx.takeScreenshot("modernchat-emoji-picker-search");
            ctx.runOnClient(mc -> dev.rtmkrptn.modernchat.chat.EmojiPopup.current().pickFirstEmoji());
            ctx.waitTick();
            check("picking inserts the emoji", "hi \uD83D\uDE03\uD83D\uDD25", inputValue(ctx));
            check("picking leaves the picker open", "true",
                    ctx.computeOnClient(mc -> String.valueOf(dev.rtmkrptn.modernchat.chat.EmojiPopup.current() != null)));
            // The GIF page carries GIPHY's attribution under the grid.
            ctx.runOnClient(mc -> dev.rtmkrptn.modernchat.chat.EmojiPopup.current().setMode(dev.rtmkrptn.modernchat.chat.EmojiPopup.Mode.GIFS));
            ctx.waitTicks(2);
            ctx.takeScreenshot("modernchat-gif-tab");
            ctx.runOnClient(mc -> dev.rtmkrptn.modernchat.chat.EmojiPopup.current().setMode(dev.rtmkrptn.modernchat.chat.EmojiPopup.Mode.EMOJI));
            ctx.waitTick();
            ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
            ctx.waitTick();
            ctx.clickScreenButton("Emoji");
            ctx.waitTicks(3);
            ctx.takeScreenshot("modernchat-emoji-picker-recent");
            ctx.runOnClient(mc -> dev.rtmkrptn.modernchat.chat.EmojiPopup.current().mouseScrolled(-12));
            ctx.waitTicks(10);
            ctx.takeScreenshot("modernchat-emoji-picker-scrolled");
            ctx.getInput().pressKey(InputConstants.KEY_TAB);
            ctx.waitTicks(3);
            check("Tab switches the picker to GIFs", "GIFS",
                    ctx.computeOnClient(mc -> String.valueOf(dev.rtmkrptn.modernchat.chat.EmojiPopup.current().mode())));
            ctx.takeScreenshot("modernchat-gif-picker-no-key");
            ctx.getInput().pressKey(InputConstants.KEY_TAB);
            ctx.waitTick();
            check("GIPHY reply parsed into a short link", "https://media.giphy.com/media/abc123/giphy-downsized.gif",
                    ctx.computeOnClient(mc -> dev.rtmkrptn.modernchat.chat.GifSearch.parse("""
                            {"data":[{"id":"abc123","title":"cat GIF","images":{
                              "fixed_width_small":{"url":"https://media0.giphy.com/media/v1.Y2lk/abc123/100w.gif?cid=x","width":"100","height":"80"},
                              "downsized":{"url":"https://media0.giphy.com/media/v1.Y2lk/abc123/giphy-downsized.gif?cid=x&rid=y"}}}]}
                            """).getFirst().shareUrl()));
            ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
            ctx.waitTick();
            check("Escape closes only the picker", "true",
                    ctx.computeOnClient(mc -> String.valueOf(dev.rtmkrptn.modernchat.compat.Mc.screen() instanceof ChatScreen && dev.rtmkrptn.modernchat.chat.EmojiPopup.current() == null)));

            step("Enter always sends");
            ctx.clickScreenButton("Emoji");
            ctx.waitTicks(2);
            ctx.getInput().typeChars("cat");
            ctx.getInput().pressKey(InputConstants.KEY_RETURN);
            waitForMessage(ctx, "Player0 hi ");
            check("Enter with the picker open sends and closes chat", "true",
                    ctx.computeOnClient(mc -> String.valueOf(dev.rtmkrptn.modernchat.compat.Mc.screen() == null && dev.rtmkrptn.modernchat.chat.EmojiPopup.current() == null)));
            openChat(ctx);
            ctx.getInput().typeChars("pin ");
            ctx.clickScreenButton("Coords");
            ctx.waitTick();
            ctx.getInput().pressKey(InputConstants.KEY_RETURN);
            waitForMessage(ctx, "pin ");
            check("Enter after clicking Coords sends once", "true",
                    ctx.computeOnClient(mc -> String.valueOf(dev.rtmkrptn.modernchat.compat.Mc.screen() == null)));
            openChat(ctx);

            step("sending a GIF closes chat");
            ctx.clickScreenButton("Emoji");
            ctx.waitTicks(3);
            ctx.runOnClient(mc -> dev.rtmkrptn.modernchat.chat.EmojiPopup.current().pickGif(new dev.rtmkrptn.modernchat.chat.GifSearch.Gif(
                    "abc", "cat", dev.rtmkrptn.modernchat.media.MediaRegistry.register(java.net.URI.create("https://media.giphy.com/media/abc/100w.gif")),
                    100, 80, "https://media.giphy.com/media/abc/giphy-downsized.gif")));
            ctx.waitTicks(2);
            check("chat closed after sending the GIF", "true", ctx.computeOnClient(mc -> String.valueOf(dev.rtmkrptn.modernchat.compat.Mc.screen() == null)));
            waitForMessage(ctx, "giphy");
            openChat(ctx);

            step("colour emoji in chat");
            fakePlayerMessage(ctx, "Alex", "gg \uD83D\uDD25\uD83D\uDC4D\uD83C\uDFFD \uD83C\uDDFA\uD83C\uDDE6 \u00A9 ok");
            GuiMessage colour = waitForMessage(ctx, "ok");
            check("emoji become colour glyphs, \u00A9 stays text", "3|true", ctx.computeOnClient(mc -> emojiGlyphs(mc, colour)));
            ctx.runOnClient(mc -> {
                ModernChatConfig.get().colorEmoji = false;
                dev.rtmkrptn.modernchat.ModernChatClient.refreshChatLayout();
            });
            check("colour emoji off: the same message goes back to plain emoji", "0|true", ctx.computeOnClient(mc -> emojiGlyphs(mc, colour)));
            // The default font draws single emoji in colour (signs, books), so off has to move every
            // emoji to the black-and-white font: none left in the default one.
            check("colour emoji off: every emoji in the black-and-white font", "0 in default, 5 in mono",
                    ctx.computeOnClient(mc -> emojiFonts(mc, colour)));
            ctx.takeScreenshot("modernchat-emoji-black-and-white");
            fakePlayerMessage(ctx, "Alex", "new \uD83D\uDE00 msg");
            GuiMessage plainNew = waitForMessage(ctx, "msg");
            check("colour emoji off: a new message too", "0 in default, 1 in mono", ctx.computeOnClient(mc -> emojiFonts(mc, plainNew)));
            ctx.runOnClient(mc -> {
                ModernChatConfig.get().colorEmoji = true;
                dev.rtmkrptn.modernchat.ModernChatClient.refreshChatLayout();
            });
            check("and back on", "3|true", ctx.computeOnClient(mc -> emojiGlyphs(mc, colour)));
            fakePlayerMessage(ctx, "Alex", "hair \uD83D\uDC68\u200D\uD83E\uDDB1\uD83D\uDC68\u200D\uD83E\uDDB1 done");
            GuiMessage hair = waitForMessage(ctx, "hair");
            check("a ZWJ emoji (man: curly hair) is one glyph", "2|false", ctx.computeOnClient(mc -> emojiGlyphs(mc, hair)));
            closeScreen(ctx);
            openChat(ctx);
            ctx.runOnClient(mc -> ((ChatScreen) dev.rtmkrptn.modernchat.compat.Mc.screen()).children().stream()
                    .filter(c -> c instanceof net.minecraft.client.gui.components.EditBox).findFirst()
                    .ifPresent(c -> ((net.minecraft.client.gui.components.EditBox) c).insertText("zwj \uD83D\uDC68\u200D\uD83E\uDDB1")));
            check("ZWJ survives typing", "true", Boolean.toString(inputValue(ctx).contains("\u200D")));
            ctx.getInput().pressKey(InputConstants.KEY_RETURN);
            GuiMessage sentZwj = waitForMessage(ctx, "zwj");
            check("ZWJ survives sending", "true", Boolean.toString(sentZwj.content().getString().contains("\u200D")));
            check("sent ZWJ emoji is one glyph", "1|false", ctx.computeOnClient(mc -> emojiGlyphs(mc, sentZwj)));
            step("links without https://");
            fakePlayerMessage(ctx, "Alex", "bare en.wikipedia.org/wiki/Dog and www.example.org, not file.txt or 1.21.4 or a@b.com");
            GuiMessage bareMsg = waitForMessage(ctx, "bare");
            check("bare addresses become https links", "[https://en.wikipedia.org/wiki/Dog, https://www.example.org]",
                    String.valueOf(MediaLinks.allRefsIn(bareMsg.content()).stream().map(r -> r.uri.toString()).toList()));

            step("system messages fade while players' messages are kept");
            ctx.runOnClient(mc -> dev.rtmkrptn.modernchat.compat.Mc.chat().addClientSystemMessage(Component.literal("system note")));
            GuiMessage sysMsg = waitForMessage(ctx, "system note");
            check("system vs player", "false|true", ctx.computeOnClient(mc ->
                    ChatMessages.fromPlayer(sysMsg) + "|" + ChatMessages.fromPlayer(bareMsg)));
            ctx.waitTicks(5); // so neither message is "just arrived" any more
            check("keep 1: system note fades, the player's message is kept", "true|true", ctx.computeOnClient(mc -> {
                ModernChatConfig.get().keepLastMessages = 1;
                int now = dev.rtmkrptn.modernchat.compat.Mc.guiTicks();
                boolean sysFades = !dev.rtmkrptn.modernchat.chat.MessageLife.kept(sysMsg);
                boolean playerKept = dev.rtmkrptn.modernchat.chat.MessageLife.kept(bareMsg);
                ModernChatConfig.get().keepSystemMessages = true;
                boolean sysKeptWhenAsked = dev.rtmkrptn.modernchat.chat.MessageLife.kept(sysMsg);
                ModernChatConfig.get().keepSystemMessages = false;
                ModernChatConfig.get().keepLastMessages = 0;
                return (sysFades && playerKept) + "|" + sysKeptWhenAsked;
            }));

            step("messages received in Classic are rebuilt when the look changes");
            String styleBefore = ctx.computeOnClient(mc -> ModernChatConfig.get().chatStyle);
            ctx.runOnClient(mc -> { ModernChatConfig.get().chatStyle = "classic"; ChatMessages.restyleAll(); });
            fakePlayerMessage(ctx, "Alex", "said in classic");
            check("in Classic: vanilla <name> form", "true", ctx.computeOnClient(mc ->
                    String.valueOf(waitlessFind(mc, "said in classic").content().getString().startsWith("<Alex>"))));
            ctx.runOnClient(mc -> { ModernChatConfig.get().chatStyle = "messenger"; ChatMessages.restyleAll(); });
            check("in Messenger: restyled as Alex's message", "INCOMING|false", ctx.computeOnClient(mc -> {
                GuiMessage m = waitlessFind(mc, "said in classic");
                ChatMessages.Meta meta = ChatMessages.meta(m.content());
                return (meta == null ? "null" : meta.kind().name()) + "|" + m.content().getString().startsWith("<Alex>");
            }));
            ctx.runOnClient(mc -> { ModernChatConfig.get().chatStyle = styleBefore; ChatMessages.restyleAll(); });

            String bald = "bald \uD83D\uDC68\u200D\uD83E\uDDB2 \uD83D\uDC68\uD83C\uDFFD\u200D\uD83E\uDDB2 \uD83C\uDDFA\uD83C\uDDE6 ok";
            check("text box: bald man is one glyph, no padding", "true|true", ctx.computeOnClient(mc -> {
                net.minecraft.util.FormattedCharSequence f = dev.rtmkrptn.modernchat.emoji.ColorEmoji.formatInput(bald, mc.font);
                int[] glyphs = {0};
                if (f != null) f.accept((i, st, cp) -> {
                    if (st.getFont().equals(dev.rtmkrptn.modernchat.emoji.ColorEmoji.FONT)) glyphs[0]++;
                    return true;
                });
                return (glyphs[0] == 3) + "|" + (f != null && mc.font.width(f) < mc.font.width(bald));
            }));
            openChat(ctx);
            // "ab👨‍🦲cd": the cursor steps over the emoji as a whole, and Backspace deletes all of it.
            String man = "\uD83D\uDC68\u200D\uD83E\uDDB2";
            ctx.runOnClient(mc -> ((ChatScreen) dev.rtmkrptn.modernchat.compat.Mc.screen()).children().stream()
                    .filter(c -> c instanceof net.minecraft.client.gui.components.EditBox).findFirst()
                    .ifPresent(c -> ((net.minecraft.client.gui.components.EditBox) c).setValue("ab" + man + "cd")));
            java.util.function.Supplier<Integer> cursor = () -> ctx.computeOnClient(mc -> ((ChatScreen) dev.rtmkrptn.modernchat.compat.Mc.screen()).children().stream()
                    .filter(c -> c instanceof net.minecraft.client.gui.components.EditBox).findFirst()
                    .map(c -> ((net.minecraft.client.gui.components.EditBox) c).getCursorPosition()).orElse(-1));
            ctx.getInput().pressKey(InputConstants.KEY_LEFT);
            ctx.getInput().pressKey(InputConstants.KEY_LEFT);
            int beforeLeft = cursor.get();
            ctx.getInput().pressKey(InputConstants.KEY_LEFT);
            int afterLeft = cursor.get();
            ctx.getInput().pressKey(InputConstants.KEY_RIGHT);
            int afterRight = cursor.get();
            check("cursor steps over the emoji", (2 + man.length()) + "|2|" + (2 + man.length()), beforeLeft + "|" + afterLeft + "|" + afterRight);
            ctx.runOnClient(mc -> ((ChatScreen) dev.rtmkrptn.modernchat.compat.Mc.screen()).children().stream()
                    .filter(c -> c instanceof net.minecraft.client.gui.components.EditBox).findFirst()
                    .ifPresent(c -> ((net.minecraft.client.gui.components.EditBox) c).setCursorPosition(3)));
            check("cursor cannot stand inside it", "2", String.valueOf(cursor.get()));
            ctx.runOnClient(mc -> ((ChatScreen) dev.rtmkrptn.modernchat.compat.Mc.screen()).children().stream()
                    .filter(c -> c instanceof net.minecraft.client.gui.components.EditBox).findFirst()
                    .ifPresent(c -> ((net.minecraft.client.gui.components.EditBox) c).setCursorPosition(2 + man.length())));
            ctx.getInput().pressKey(InputConstants.KEY_BACKSPACE);
            check("Backspace deletes the whole emoji", "abcd", inputValue(ctx));
            closeScreen(ctx);
            openChat(ctx);
            ctx.runOnClient(mc -> {
                if (dev.rtmkrptn.modernchat.compat.Mc.screen() instanceof ChatScreen chat) {
                    chat.children().stream().filter(c -> c instanceof net.minecraft.client.gui.components.EditBox).findFirst()
                            .ifPresent(c -> ((net.minecraft.client.gui.components.EditBox) c).setValue(
                                    "\u270C\uFE0F\u261D\uFE0F\u2764\uFE0F\u263A\uFE0F \uD83D\uDC4B\uD83C\uDFFD \uD83D\uDC68\u200D\uD83E\uDDB2 \u00A9\u2122\u2714\u2665 ok"));
                }
            });
            ctx.waitTick();
            ctx.takeScreenshot("modernchat-colour-emoji");

            step("chat styles");
            for (String style : new String[]{"messenger", "classic", "modern"}) {
                ctx.runOnClient(mc -> {
                    dev.rtmkrptn.modernchat.chat.ChatMessages.setLook(style);
                    dev.rtmkrptn.modernchat.ModernChatClient.refreshChatLayout();
                });
                ctx.waitTicks(2);
                check("style " + style, style, ctx.computeOnClient(mc -> dev.rtmkrptn.modernchat.design.Design.current().look().name().toLowerCase(java.util.Locale.ROOT)));
                if (!style.equals("modern")) ctx.takeScreenshot("modernchat-style-" + style);
                if (style.equals("messenger")) {
                    closeScreen(ctx);
                    ctx.waitTicks(2);
                    ctx.takeScreenshot("modernchat-style-messenger-closed");
                    openChat(ctx);
                }
            }

            step("coords button");
            ctx.clickScreenButton("Coords");
            ctx.waitTick();
            check("coords inserted", "true", Boolean.toString(inputValue(ctx).contains("in the Overworld")));

            step("settings from the toolbar");
            ctx.clickScreenButton("Settings");
            ctx.waitForScreen(SettingsScreen.class);
            ctx.takeScreenshot("modernchat-settings");
            ctx.clickScreenButton("Group messages within: 1 min");
            ctx.waitTick();
            check("group button steps 1 min -> 2 min", "120",
                    ctx.computeOnClient(mc -> String.valueOf(dev.rtmkrptn.modernchat.config.ModernChatConfig.get().groupWindowSeconds)));
            ctx.runOnClient(mc -> dev.rtmkrptn.modernchat.config.ModernChatConfig.get().groupWindowSeconds = 60);
            ctx.clickScreenButton("Pictures & GIFs");
            ctx.waitTick();
            ctx.takeScreenshot("modernchat-settings-media");
            ctx.clickScreenButton("Picture quality: Normal");
            ctx.waitTicks(20);
            check("quality button steps Normal -> High", "high",
                    ctx.computeOnClient(mc -> dev.rtmkrptn.modernchat.config.ModernChatConfig.get().mediaQuality));
            String gifLow = reloadAt(ctx, "low");
            String gifBest = reloadAt(ctx, "best");
            check("Best quality gives the GIF a sharper texture than Low (GUI scale 2)",
                    String.valueOf(Integer.parseInt(gifLow) * 2), gifBest);
            ctx.runOnClient(mc -> dev.rtmkrptn.modernchat.config.ModernChatConfig.get().mediaQuality = "normal");
            ctx.clickScreenButton("Clipboard");
            ctx.waitTick();
            ctx.takeScreenshot("modernchat-settings-clipboard");
            ctx.clickScreenButton("Chat");
            ctx.waitTick();
            ctx.clickScreenButton("gui.done");
            ctx.waitForScreen(ChatScreen.class);
            closeScreen(ctx);

            step("clipboard history from in-game copies + J opens chat with the clipboard");
            ctx.runOnClient(mc -> mc.keyboardHandler.setClipboard("a much longer piece of text that was copied in game so the card shows two lines of it and cuts the rest"));
            ctx.runOnClient(mc -> mc.keyboardHandler.setClipboard("copied in game"));
            check("history top entry", "copied in game", ctx.computeOnClient(mc -> ClipboardHistory.entries().getFirst()));
            ctx.getInput().pressKey(InputConstants.KEY_J);
            ctx.waitForScreen(ChatScreen.class);
            ctx.waitTick();
            check("J opens the clipboard popup", "true", ctx.computeOnClient(mc -> Boolean.toString(ClipboardPopup.current() != null)));
            ctx.takeScreenshot("modernchat-clipboard");
            ctx.getInput().typeChars("longer");
            ctx.waitTick();
            check("search filters", "1", ctx.computeOnClient(mc -> String.valueOf(ClipboardPopup.current().shown().size())));
            ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
            ctx.waitTick();
            check("Escape closes only the popup", "true", ctx.computeOnClient(mc ->
                    Boolean.toString(ClipboardPopup.current() == null && dev.rtmkrptn.modernchat.compat.Mc.screen() instanceof ChatScreen)));
            closeScreen(ctx);

            step("Ctrl+Shift+V in chat pastes from history");
            openChat(ctx);
            ctx.getInput().typeChars("paste: ");
            // TestInput sends key events with modifiers=0 even while modifier keys are held, so
            // deliver the event the real keyboard would: V with Shift and the platform's
            // shortcut modifier (Cmd on macOS, Ctrl elsewhere), through the game's keyboard handler as a
            // real key comes (the input bar's shortcuts sit there).
            ctx.runOnClient(mc -> Keyboard.key(mc, InputConstants.PRESS,
                    dev.rtmkrptn.modernchat.compat.Mc.keyEvent(InputConstants.KEY_V, 'v', 1 | InputQuirks.EDIT_SHORTCUT_KEY_MODIFIER)));
            ctx.runOnClient(mc -> Keyboard.key(mc, InputConstants.RELEASE,
                    dev.rtmkrptn.modernchat.compat.Mc.keyEvent(InputConstants.KEY_V, 'v', 0)));
            ctx.waitTick();
            check("shortcut opens the popup", "true", ctx.computeOnClient(mc -> Boolean.toString(ClipboardPopup.current() != null)));
            ctx.runOnClient(mc -> ClipboardPopup.current().paste(0));
            ctx.waitTick();
            check("pasted at cursor, popup closed", "paste: copied in game|true", ctx.computeOnClient(mc ->
                    ((ChatScreen) dev.rtmkrptn.modernchat.compat.Mc.screen()).children().stream()
                            .filter(c -> c instanceof net.minecraft.client.gui.components.EditBox).findFirst()
                            .map(c -> ((net.minecraft.client.gui.components.EditBox) c).getValue()).orElse("")
                            + "|" + (ClipboardPopup.current() == null)));
            closeScreen(ctx);

            step("anti-spam hides a message repeated more than the limit");
            check("anti-spam is on by default, after 3", "3", String.valueOf(new ModernChatConfig().antiSpamRepeats));
            ctx.runOnClient(mc -> { ModernChatConfig.get().antiSpamRepeats = 2; dev.rtmkrptn.modernchat.chat.AntiSpam.reset(); });
            for (int i = 0; i < 5; i++) fakePlayerMessage(ctx, "Spammer", "BUY CHEAP STUFF");
            fakePlayerMessage(ctx, "Spammer", "something else");
            check("only 2 copies shown, other text still shown", "2|1", ctx.computeOnClient(mc ->
                    messages(mc).stream().filter(m -> m.content().getString().contains("BUY CHEAP STUFF")).count() + "|"
                            + messages(mc).stream().filter(m -> m.content().getString().contains("something else")).count()));
            for (int i = 0; i < 4; i++) sendChat(ctx, "my own repeat");
            ctx.waitTicks(5);
            check("own messages are never hidden", "4", ctx.computeOnClient(mc ->
                    String.valueOf(messages(mc).stream().filter(m -> m.content().getString().contains("my own repeat")).count())));
            ctx.runOnClient(mc -> { ModernChatConfig.get().antiSpamRepeats = 0; dev.rtmkrptn.modernchat.chat.AntiSpam.reset(); });

            closeScreen(ctx);

            step("a kept message stays at the bottom after newer system messages fade");
            closeScreen(ctx);
            ctx.runOnClient(mc -> { dev.rtmkrptn.modernchat.compat.Mc.chat().clearMessages(false); ModernChatConfig.get().keepLastMessages = 1; });
            fakePlayerMessage(ctx, "Alex", "kept at the bottom");
            ctx.waitTicks(3);
            java.util.function.Supplier<String> keptY = () -> ctx.computeOnClient(mc -> {
                GuiMessage m = waitlessFind(mc, "kept at the bottom");
                GuiMessage.Line line = null;
                for (GuiMessage.Line l : ((dev.rtmkrptn.modernchat.mixin.ChatComponentAccessor) dev.rtmkrptn.modernchat.compat.Mc.chat()).modernchat$trimmedMessages()) {
                    if (l.parent() == m) { line = l; break; }
                }
                float[] p = line == null ? null : dev.rtmkrptn.modernchat.chat.ChatSelection.screenPoint(line, 0);
                return p == null ? "not drawn" : String.valueOf(Math.round(p[1]));
            });
            String yAlone = keptY.get();
            ctx.runOnClient(mc -> {
                dev.rtmkrptn.modernchat.compat.Mc.chat().addClientSystemMessage(Component.literal("fades first, one"));
                dev.rtmkrptn.modernchat.compat.Mc.chat().addClientSystemMessage(Component.literal("fades first, two"));
            });
            ctx.waitTicks(3);
            String yWithSystem = keptY.get();
            ctx.waitTicks(210);
            check("kept message moves up while system lines show, back down once they fade",
                    "true|" + yAlone, (!yWithSystem.equals(yAlone)) + "|" + keptY.get());

            step("a message pushed out of the kept ones goes at once, as its style animates it");
            ctx.waitTicks(220); // let the older lines fade, so only the kept ones show
            fakePlayerMessage(ctx, "Alex", "first kept, then pushed out");
            GuiMessage pushed = waitForMessage(ctx, "first kept, then pushed out");
            ctx.waitTicks(250); // older than vanilla's 10 s: shown only because it is kept
            fakePlayerMessage(ctx, "Bob", "the newer one"); // another player: Alex's card would join it and fade with it
            ctx.waitTicks(2);
            check("pushed-out message has left the closed chat", "false", ctx.computeOnClient(mc ->
                    String.valueOf(dev.rtmkrptn.modernchat.chat.MessageLife.inClosedChat(pushed))));
            ctx.waitTicks(30);
            check("then gone, and its place closed up", "true|true", ctx.computeOnClient(mc -> {
                var node = dev.rtmkrptn.modernchat.chat.view.ChatView.node(pushed);
                boolean gone = node == null || node.alpha() == 0;
                return gone + "|" + (dev.rtmkrptn.modernchat.chat.view.ChatView.active() ? dev.rtmkrptn.modernchat.chat.view.ChatView.settled() : dev.rtmkrptn.modernchat.chat.FadeCollapse.settled());
            }));

            step("with keep links & media off, a link message fades even among the newest");
            check("links & media are kept by default", "true", String.valueOf(new ModernChatConfig().keepMediaMessages));
            fakePlayerMessage(ctx, "Alex", "plain words kept");
            fakePlayerMessage(ctx, "Alex", "look https://example.com/page");
            GuiMessage plainKept = waitForMessage(ctx, "plain words kept");
            GuiMessage linkMsg = waitForMessage(ctx, "example.com/page");
            ctx.waitTicks(5);
            check("media off: the link fades, the plain message is kept; on: the link is kept", "true|true|true", ctx.computeOnClient(mc -> {
                int now = dev.rtmkrptn.modernchat.compat.Mc.guiTicks();
                ModernChatConfig.get().keepMediaMessages = false;
                boolean linkFades = !dev.rtmkrptn.modernchat.chat.MessageLife.kept(linkMsg);
                boolean plainKeptNow = dev.rtmkrptn.modernchat.chat.MessageLife.kept(plainKept);
                ModernChatConfig.get().keepMediaMessages = true;
                boolean linkKept = dev.rtmkrptn.modernchat.chat.MessageLife.kept(linkMsg);
                return linkFades + "|" + plainKeptNow + "|" + linkKept;
            }));
            ctx.runOnClient(mc -> ModernChatConfig.get().keepLastMessages = 0);

            step("messenger: a faded service message comes back smoothly when chat opens (frames)");
            closeScreen(ctx);
            String styleKept = ctx.computeOnClient(mc -> ModernChatConfig.get().chatStyle);
            ctx.runOnClient(mc -> {
                dev.rtmkrptn.modernchat.compat.Mc.chat().clearMessages(false);
                ModernChatConfig.get().chatStyle = "messenger";
                ModernChatConfig.get().keepLastMessages = 1;
            });
            fakePlayerMessage(ctx, "Alex", "kept above the service line");
            ctx.runOnClient(mc -> dev.rtmkrptn.modernchat.compat.Mc.chat().addClientSystemMessage(Component.translatableWithFallback("commands.modernchat.demo",
                    "minecraft:overworld is now at time marker minecraft:day, a service line long enough to wrap")));
            ctx.waitTicks(230);
            ctx.takeScreenshot("modernchat-collapse-closed");
            ctx.runOnClient(mc -> dev.rtmkrptn.modernchat.design.motion.Motion.fixedStep = 0.02f);
            openChat(ctx);
            for (int f = 0; f < 6; f++) {
                ctx.takeScreenshot("modernchat-collapse-open-" + f);
                ctx.waitTick();
            }
            closeScreen(ctx);
            for (int f = 0; f < 3; f++) {
                ctx.takeScreenshot("modernchat-collapse-close-" + f);
                ctx.waitTick();
            }
            step("messenger: a GIF pushed out of the kept ones fades, gives up its place, comes back (frames)");
            ctx.runOnClient(mc -> {
                dev.rtmkrptn.modernchat.design.motion.Motion.fixedStep = 0;
                dev.rtmkrptn.modernchat.compat.Mc.chat().clearMessages(false);
            });
            fakePlayerMessage(ctx, "Alex", "older line above the gif");
            fakePlayerMessage(ctx, "Alex", GIF_URL);
            MediaRef keptGif = MediaLinks.refsIn(waitForMessage(ctx, "Rotating_earth").content()).get(0);
            ctx.waitFor(mc -> keptGif.state() == MediaRef.State.READY || keptGif.state() == MediaRef.State.FAILED, LOAD_TIMEOUT_TICKS);
            ctx.waitTicks(230);
            ctx.takeScreenshot("modernchat-gifcollapse-kept");
            fakePlayerMessage(ctx, "Bob", "newer than the gif");
            ctx.runOnClient(mc -> dev.rtmkrptn.modernchat.design.motion.Motion.fixedStep = 0.02f);
            for (int f = 0; f < 8; f++) {
                ctx.takeScreenshot("modernchat-gifcollapse-push-" + f);
                ctx.waitTicks(3);
            }
            ctx.waitTicks(20);
            ctx.takeScreenshot("modernchat-gifcollapse-gone");
            openChat(ctx);
            for (int f = 0; f < 4; f++) {
                ctx.takeScreenshot("modernchat-gifcollapse-open-" + f);
                ctx.waitTick();
            }
            closeScreen(ctx);
            for (int f = 0; f < 3; f++) {
                ctx.takeScreenshot("modernchat-gifcollapse-close-" + f);
                ctx.waitTick();
            }
            step("scrolled up, rebuilding the lines (a picture loading) keeps the view where it is");
            ctx.runOnClient(mc -> {
                dev.rtmkrptn.modernchat.design.motion.Motion.fixedStep = 0;
                dev.rtmkrptn.modernchat.compat.Mc.chat().clearMessages(false);
                ModernChatConfig.get().keepLastMessages = 0;
            });
            for (int n = 0; n < 12; n++) fakePlayerMessage(ctx, n % 2 == 0 ? "Alex" : "Bob", "scroll filler line " + n);
            openChat(ctx);
            ctx.runOnClient(mc -> dev.rtmkrptn.modernchat.chat.SmoothScroll.scrollBy(40));
            ctx.waitTicks(20);
            String scrolledBefore = ctx.computeOnClient(mc -> String.valueOf(dev.rtmkrptn.modernchat.chat.SmoothScroll.current()));
            ctx.runOnClient(mc -> dev.rtmkrptn.modernchat.ModernChatClient.refreshChatLayout());
            ctx.waitTicks(2);
            check("scroll position after a rebuild", scrolledBefore,
                    ctx.computeOnClient(mc -> String.valueOf(dev.rtmkrptn.modernchat.chat.SmoothScroll.current())));
            closeScreen(ctx);

            step("each design system moves messages its own way");
            String styleBeforeMotion = ctx.computeOnClient(mc -> ModernChatConfig.get().chatStyle);
            String me = ctx.computeOnClient(mc -> mc.player.getGameProfile().name());
            ctx.runOnClient(mc -> {
                dev.rtmkrptn.modernchat.compat.Mc.chat().clearMessages(false);
                ModernChatConfig.get().chatStyle = "messenger";
                ModernChatConfig.get().keepLastMessages = 0;
            });
            fakePlayerMessage(ctx, "Bob", "a bubble from the left");
            fakePlayerMessage(ctx, me, "mine from the right");
            GuiMessage left = waitForMessage(ctx, "a bubble from the left");
            GuiMessage right = waitForMessage(ctx, "mine from the right");
            check("messenger: someone else's bubble flies in from the left, yours from the right", "true|true|true", ctx.computeOnClient(mc -> {
                var d = dev.rtmkrptn.modernchat.design.Design.MESSENGER;
                return (dev.rtmkrptn.modernchat.module.feed.Feed.pose(d, left, 0, 0).dx() < 0) + "|" + (dev.rtmkrptn.modernchat.module.feed.Feed.pose(d, right, 0, 0).dx() > 0)
                        + "|" + (dev.rtmkrptn.modernchat.module.feed.Feed.pose(d, right, 1, 0) == dev.rtmkrptn.modernchat.design.motion.MessagePose.REST);
            }));
            check("classic: a new line rises into place; modern: it stays put", "true|true", ctx.computeOnClient(mc ->
                    (dev.rtmkrptn.modernchat.module.feed.Feed.pose(dev.rtmkrptn.modernchat.design.Design.CLASSIC, left, 0, 0).dy() > 0) + "|"
                            + !dev.rtmkrptn.modernchat.module.feed.Feed.pose(dev.rtmkrptn.modernchat.design.Design.MODERN, left, 0, 0).moves()));
            ctx.waitTicks(20);
            ctx.runOnClient(mc -> dev.rtmkrptn.modernchat.design.motion.Motion.fixedStep = 0.02f);
            fakePlayerMessage(ctx, "Bob", "flying in");
            for (int f = 0; f < 8; f++) {
                ctx.takeScreenshot("modernchat-messenger-flyin-" + f);
                ctx.waitTick();
            }
            fakePlayerMessage(ctx, me, "and mine");
            for (int f = 0; f < 8; f++) {
                ctx.takeScreenshot("modernchat-messenger-flyin-own-" + f);
                ctx.waitTick();
            }
            ctx.runOnClient(mc -> dev.rtmkrptn.modernchat.design.motion.Motion.fixedStep = 0);
            ctx.waitTicks(20);
            check("the bubbles come to rest", "true", ctx.computeOnClient(mc -> String.valueOf(dev.rtmkrptn.modernchat.chat.view.ChatView.settled())));

            step("always show last: the last group keeps all of the newest card");
            ctx.runOnClient(mc -> {
                dev.rtmkrptn.modernchat.compat.Mc.chat().clearMessages(false);
                ModernChatConfig.get().chatStyle = "modern";
                ModernChatConfig.get().keepLastMessages = ModernChatConfig.KEEP_LAST_GROUP;
            });
            fakePlayerMessage(ctx, "Bob", "bob fades");
            fakePlayerMessage(ctx, "Alex", "group one");
            fakePlayerMessage(ctx, "Alex", "group two");
            fakePlayerMessage(ctx, "Alex", "group three");
            ctx.waitTicks(240);
            check("the newest card stays whole, the one before fades", "true|true|true|false", ctx.computeOnClient(mc -> {
                java.util.function.Function<String, Boolean> shown = t -> {
                    var n = dev.rtmkrptn.modernchat.chat.view.ChatView.node(waitlessFind(mc, t));
                    return n != null && n.alpha() > 0.9f;
                };
                return shown.apply("group one") + "|" + shown.apply("group two") + "|" + shown.apply("group three") + "|" + shown.apply("bob fades");
            }));
            ctx.runOnClient(mc -> {
                dev.rtmkrptn.modernchat.compat.Mc.chat().clearMessages(false);
                ModernChatConfig.get().keepLastMessages = 0;
                ModernChatConfig.get().chatStyle = styleBeforeMotion;
            });

            step("themes: each style's look comes from its own editable theme");
            closeScreen(ctx);
            String lookBeforeTheme = ctx.computeOnClient(mc -> dev.rtmkrptn.modernchat.design.Design.current().look().name());
            ctx.runOnClient(mc -> {
                dev.rtmkrptn.modernchat.compat.Mc.chat().clearMessages(false);
                dev.rtmkrptn.modernchat.chat.ChatMessages.setLook("modern");
            });
            fakePlayerMessage(ctx, "Alex", "theme preview: hello");
            fakePlayerMessage(ctx, "Alex", "a second line in the same card");
            fakePlayerMessage(ctx, "Bob", "and someone else");
            sendChat(ctx, "my own message");
            ctx.waitTicks(10);
            check("vanilla's chat takes width and text size from the theme", "200|0.75", ctx.computeOnClient(mc -> {
                var t = dev.rtmkrptn.modernchat.design.theme.Themes.of(dev.rtmkrptn.modernchat.design.Look.MODERN);
                float sizeBefore = t.textSize;
                int widthBefore = t.width;
                t.width = 200;
                t.textSize = 0.75f;
                dev.rtmkrptn.modernchat.design.theme.Themes.touch(dev.rtmkrptn.modernchat.design.Look.MODERN);
                String got;
                try {
                    var w = ChatComponent.class.getDeclaredMethod("getWidth");
                    var sc = ChatComponent.class.getDeclaredMethod("getScale");
                    w.setAccessible(true);
                    sc.setAccessible(true);
                    got = w.invoke(dev.rtmkrptn.modernchat.compat.Mc.chat()) + "|" + sc.invoke(dev.rtmkrptn.modernchat.compat.Mc.chat());
                } catch (ReflectiveOperationException e) {
                    got = e.toString();
                }
                t.width = widthBefore;
                t.textSize = sizeBefore;
                dev.rtmkrptn.modernchat.design.theme.Themes.touch(dev.rtmkrptn.modernchat.design.Look.MODERN);
                return got;
            }));
            check("vanilla's own options are left alone", "true", ctx.computeOnClient(mc ->
                    String.valueOf(mc.options.textBackgroundOpacity().get() != null)));
            check("styles have separate themes", "true", ctx.computeOnClient(mc ->
                    String.valueOf(dev.rtmkrptn.modernchat.design.theme.Themes.of(dev.rtmkrptn.modernchat.design.Look.MODERN)
                            != dev.rtmkrptn.modernchat.design.theme.Themes.of(dev.rtmkrptn.modernchat.design.Look.MESSENGER))));
            check("a speed of 2 runs the motion twice as fast", "60.0", ctx.computeOnClient(mc -> {
                var t = dev.rtmkrptn.modernchat.design.theme.Themes.of(dev.rtmkrptn.modernchat.design.Look.MODERN);
                t.speed = 2f;
                float s = ((dev.rtmkrptn.modernchat.design.motion.Curve.Ease) dev.rtmkrptn.modernchat.design.Design.current().motion().place()).speed();
                t.speed = 1f;
                return String.valueOf(s);
            }));
            // Customised: orange own cards, no rounding, more air, then the Appearance screen with its preview.
            ctx.runOnClient(mc -> {
                var t = dev.rtmkrptn.modernchat.design.theme.Themes.of(dev.rtmkrptn.modernchat.design.Look.MODERN);
                t.ownSurface = "#7A3B10";
                t.accent = "#FF8A3D";
                t.roundness = 0;
                t.gapSeparate = 14;
                t.opacity = 0.9f;
                dev.rtmkrptn.modernchat.design.theme.Themes.touch(dev.rtmkrptn.modernchat.design.Look.MODERN);
            });
            ctx.waitTicks(10);
            ctx.takeScreenshot("modernchat-theme-custom");
            ctx.runOnClient(mc -> dev.rtmkrptn.modernchat.compat.Mc.setScreen(new dev.rtmkrptn.modernchat.screen.ThemeScreen(null)));
            ctx.waitTicks(10);
            ctx.takeScreenshot("modernchat-theme-screen-modern");
            ctx.runOnClient(mc -> {
                dev.rtmkrptn.modernchat.design.theme.Themes.reset(dev.rtmkrptn.modernchat.design.Look.MODERN);
                dev.rtmkrptn.modernchat.chat.ChatMessages.setLook("messenger");
                dev.rtmkrptn.modernchat.compat.Mc.setScreen(new dev.rtmkrptn.modernchat.screen.ThemeScreen(null));
            });
            ctx.waitTicks(10);
            ctx.takeScreenshot("modernchat-theme-screen-messenger");
            ctx.runOnClient(mc -> {
                dev.rtmkrptn.modernchat.chat.ChatMessages.setLook("classic");
                dev.rtmkrptn.modernchat.compat.Mc.setScreen(new dev.rtmkrptn.modernchat.screen.ThemeScreen(null));
            });
            ctx.waitTicks(10);
            ctx.takeScreenshot("modernchat-theme-screen-classic");
            ctx.runOnClient(mc -> dev.rtmkrptn.modernchat.compat.Mc.setScreen(new net.minecraft.client.gui.screens.options.ChatOptionsScreen(null, mc.options)));
            ctx.waitTicks(5);
            ctx.takeScreenshot("modernchat-vanilla-chat-options");
            check("vanilla Chat Settings no longer offer the options themes replace", "false|false|true", ctx.computeOnClient(mc -> {
                try {
                    var m = net.minecraft.client.gui.screens.options.ChatOptionsScreen.class.getDeclaredMethod("options", net.minecraft.client.Options.class);
                    m.setAccessible(true);
                    List<?> offered = List.of((Object[]) m.invoke(null, mc.options));
                    return offered.contains(mc.options.chatScale()) + "|" + offered.contains(mc.options.textBackgroundOpacity())
                            + "|" + offered.contains(mc.options.chatVisibility());
                } catch (ReflectiveOperationException e) {
                    return e.toString();
                }
            }));
            closeScreen(ctx);
            ctx.runOnClient(mc -> dev.rtmkrptn.modernchat.chat.ChatMessages.setLook(lookBeforeTheme.toLowerCase(java.util.Locale.ROOT)));

            step("messenger: a fresh run of bubbles and a GIF, chat opened, closed and opened again (frames)");
            ctx.runOnClient(mc -> {
                dev.rtmkrptn.modernchat.compat.Mc.chat().clearMessages(false);
                ModernChatConfig.get().chatStyle = "messenger";
            });
            for (String t : new String[]{"tsyap", "ym", "efvpfvm", "apvam"}) fakePlayerMessage(ctx, me, t);
            fakePlayerMessage(ctx, me, GIF_URL + "?flick");
            ctx.waitTicks(40);
            ctx.runOnClient(mc -> dev.rtmkrptn.modernchat.design.motion.Motion.fixedStep = 0.016f);
            ctx.takeScreenshot("modernchat-mflick-closed");
            openChat(ctx);
            for (int f = 0; f < 14; f++) {
                ctx.takeScreenshot("modernchat-mflick-open-" + f);
                ctx.waitTick();
            }
            closeScreen(ctx);
            for (int f = 0; f < 4; f++) {
                ctx.takeScreenshot("modernchat-mflick-close-" + f);
                ctx.waitTick();
            }
            openChat(ctx);
            for (int f = 0; f < 14; f++) {
                ctx.takeScreenshot("modernchat-mflick-reopen-" + f);
                ctx.waitTick();
            }
            closeScreen(ctx);
            ctx.runOnClient(mc -> {
                dev.rtmkrptn.modernchat.design.motion.Motion.fixedStep = 0;
                dev.rtmkrptn.modernchat.compat.Mc.chat().clearMessages(false);
                ModernChatConfig.get().chatStyle = styleBeforeMotion;
            });

            step("messenger: a kept group with GIFs moves smoothly when chat opens and closes (frames)");
            ctx.runOnClient(mc -> {
                dev.rtmkrptn.modernchat.design.motion.Motion.fixedStep = 0;
                dev.rtmkrptn.modernchat.compat.Mc.chat().clearMessages(false);
                ModernChatConfig.get().keepLastMessages = 3;
            });
            fakePlayerMessage(ctx, "Bob", "an old line that fades");
            fakePlayerMessage(ctx, "Alex", "look at this");
            fakePlayerMessage(ctx, "Alex", GIF_URL);
            fakePlayerMessage(ctx, "Alex", GIF_URL + "?2");
            ctx.waitTicks(40);
            ctx.waitTicks(230);
            ctx.runOnClient(mc -> dev.rtmkrptn.modernchat.design.motion.Motion.fixedStep = 0.004f);
            ctx.takeScreenshot("modernchat-gifgroup-closed");
            openChat(ctx);
            for (int f = 0; f < 6; f++) {
                ctx.takeScreenshot("modernchat-gifgroup-open-" + f);
                ctx.waitTick();
            }
            ctx.waitTicks(10);
            closeScreen(ctx);
            for (int f = 0; f < 6; f++) {
                ctx.takeScreenshot("modernchat-gifgroup-close-" + f);
                ctx.waitTick();
            }
            step("modern, keep 3: closing chat, the GIF above the kept group goes and the whole group slides (frames)");
            ctx.runOnClient(mc -> {
                dev.rtmkrptn.modernchat.design.motion.Motion.fixedStep = 0;
                dev.rtmkrptn.modernchat.compat.Mc.chat().clearMessages(false);
                ModernChatConfig.get().chatStyle = "modern";
                ModernChatConfig.get().keepLastMessages = 3;
            });
            ctx.runOnClient(mc -> ModernChatConfig.get().keepMediaMessages = false);
            fakePlayerMessage(ctx, "Alex", "kept one");
            fakePlayerMessage(ctx, "Alex", "kept two");
            fakePlayerMessage(ctx, "Alex", "kept three");
            fakePlayerMessage(ctx, "Alex", GIF_URL); // newest, but not kept: it goes, the texts slide down
            // A new run (as after a minute's pause): its own card, further apart than the first's.
            ctx.runOnClient(mc -> ModernChatConfig.get().groupWindowSeconds = 0);
            ctx.waitTicks(25);
            fakePlayerMessage(ctx, "Alex", GIF_URL + "?bagel");
            ctx.waitTicks(25);
            fakePlayerMessage(ctx, "Alex", "https://example.org/a-link");
            ctx.runOnClient(mc -> ModernChatConfig.get().groupWindowSeconds = 60);
            ctx.waitTicks(250);
            openChat(ctx);
            ctx.waitTicks(10);
            ctx.runOnClient(mc -> dev.rtmkrptn.modernchat.design.motion.Motion.fixedStep = 0.004f);
            closeScreen(ctx);
            for (int f = 0; f < 8; f++) {
                ctx.takeScreenshot("modernchat-keptgroup-close-" + f);
                ctx.waitTick();
            }
            ctx.waitTicks(20);
            ctx.takeScreenshot("modernchat-keptgroup-closed");
            ctx.runOnClient(mc -> ModernChatConfig.get().keepMediaMessages = true);
            openChat(ctx);
            for (int f = 0; f < 4; f++) {
                ctx.takeScreenshot("modernchat-keptgroup-open-" + f);
                ctx.waitTick();
            }
            closeScreen(ctx);
            ctx.runOnClient(mc -> {
                dev.rtmkrptn.modernchat.design.motion.Motion.fixedStep = 0;
                ModernChatConfig.get().chatStyle = styleKept;
                ModernChatConfig.get().keepLastMessages = 0;
            });

            step("opening chat over a fresh card: its top stays put");
            closeScreen(ctx);
            ctx.runOnClient(mc -> {
                dev.rtmkrptn.modernchat.compat.Mc.chat().clearMessages(false);
                ModernChatConfig.get().chatStyle = "modern";
                ModernChatConfig.get().keepLastMessages = 0;
            });
            fakePlayerMessage(ctx, "Bob", "an older line, gone by now");
            ctx.waitTicks(210);
            fakePlayerMessage(ctx, "Alex", "ыпы");
            fakePlayerMessage(ctx, "Alex", GIF_URL);
            ctx.waitFor(mc -> MediaLinks.refsIn(waitlessFind(mc, "Rotating_earth").content()).stream()
                    .allMatch(r -> r.state() == MediaRef.State.READY), LOAD_TIMEOUT_TICKS);
            ctx.waitTicks(5);
            ctx.takeScreenshot("modernchat-freshopen-closed");
            // One animation step per frame: the top message's card edge must grow in smoothly.
            ctx.runOnClient(mc -> dev.rtmkrptn.modernchat.design.motion.Motion.fixedStep = 0.02f);
            openChat(ctx);
            for (int i = 0; i < 12; i++) {
                ctx.takeScreenshot("modernchat-freshopen-" + i);
                ctx.waitTick();
            }
            ctx.runOnClient(mc -> dev.rtmkrptn.modernchat.design.motion.Motion.fixedStep = 0);
            closeScreen(ctx);

            step("a server's own chat format: the player is found, grouped, and anti-junk cleans it");
            closeScreen(ctx);
            ctx.runOnClient(mc -> {
                dev.rtmkrptn.modernchat.compat.Mc.chat().clearMessages(false);
                ModernChatConfig.get().chatStyle = "modern";
                ModernChatConfig.get().antiJunk = true;
                var chat = dev.rtmkrptn.modernchat.compat.Mc.chat();
                chat.addClientSystemMessage(Component.literal("(G) ").withColor(0x55FF55)
                        .append(Component.literal("[KD] ").withColor(0xAAAAAA))
                        .append(Component.literal("(EXTREME) ").withColor(0xAA00FF))
                        .append(Component.literal("LADA_80 #LipsiHA ").withColor(0xFF55FF))
                        .append(Component.literal("» ").withColor(0x55FFFF))
                        .append(Component.literal("сижу слушаю как играет")));
                chat.addClientSystemMessage(Component.literal("(G) [KD] (EXTREME) LADA_80 #LipsiHA » будет, ты чё"));
                chat.addClientSystemMessage(Component.literal("(G) JuicyCouture [LEGEND] Vextron_ ➠ правила читать надо"));
                chat.addClientSystemMessage(Component.literal("($) (MAESTRO) Kolocok Персик » /warp med"));
                chat.addClientSystemMessage(Component.literal("Welcome! Have fun: rules at /rules"));
                chat.addClientSystemMessage(Component.literal("The microphone records only silence. Check System Settings → Privacy & Security"));
                chat.addClientSystemMessage(Component.literal("Open Settings → Sound and pick the input"));
                chat.addClientSystemMessage(Component.empty().append(Component.literal("VIP ").withColor(0xFFAA00)).append(Component.literal("Steve_ → coloured rank works").withColor(0xFFFFFF)));
            });
            ctx.waitTicks(3);
            java.util.function.Function<String, String> who = needle -> ctx.computeOnClient(mc -> {
                var meta = dev.rtmkrptn.modernchat.chat.ChatMessages.meta(waitlessFind(mc, needle).content());
                return meta == null ? "none" : meta.senderName() + (meta.stacked() ? "+" : "");
            });
            check("server format: name after ranks and before a clan tag", "LADA_80", who.apply("сижу слушаю"));
            check("server format: same player's next line groups", "LADA_80+", who.apply("будет, ты чё"));
            check("server format: clan before the rank", "Vextron_", who.apply("правила читать"));
            check("server format: a title after the name", "Kolocok", who.apply("/warp med"));
            check("server format: a plain line is not a player's", "null", who.apply("rules at /rules"));
            check("server format: a sentence with an arrow is not a player's", "null", who.apply("Privacy & Security"));
            check("server format: plain words before an arrow are not ranks", "null", who.apply("pick the input"));
            check("server format: a coloured rank before the name still works", "Steve_", who.apply("coloured rank works"));
            check("anti-junk leaves only the name", "LADA_80 будет, ты чё",
                    ctx.computeOnClient(mc -> waitlessFind(mc, "будет, ты чё").content().getString()));
            ctx.runOnClient(mc -> dev.rtmkrptn.modernchat.compat.Mc.setScreen(new ChatScreen("", false)));
            ctx.waitTicks(5);
            ctx.takeScreenshot("modernchat-server-format-clean");
            ctx.runOnClient(mc -> {
                ModernChatConfig.get().antiJunk = false;
                dev.rtmkrptn.modernchat.chat.ChatMessages.restyleAll();
            });
            ctx.waitTicks(3);
            check("anti-junk off keeps the sender part", "true", Boolean.toString(ctx.computeOnClient(mc ->
                    waitlessFind(mc, "будет, ты чё").content().getString().startsWith("(G) [KD] (EXTREME) LADA_80 #LipsiHA »"))));
            ctx.takeScreenshot("modernchat-server-format-full");
            closeScreen(ctx);

            step("a mod keeps space free under the closed chat");
            ctx.waitTicks(20);
            int bottomBefore = ctx.computeOnClient(mc -> dev.rtmkrptn.modernchat.chat.ChatLayoutState.chatBottom());
            ctx.runOnClient(mc -> dev.rtmkrptn.modernchat.api.ChatHud.reserveBelowMessages(() -> 50));
            ctx.waitTicks(30);
            int bottomAfter = ctx.computeOnClient(mc -> dev.rtmkrptn.modernchat.chat.ChatLayoutState.chatBottom());
            double chatScale = ctx.computeOnClient(mc -> mc.options.chatScale().get());
            ctx.runOnClient(mc -> dev.rtmkrptn.modernchat.api.ChatHud.reserveBelowMessages(null));
            int wantLift = ctx.computeOnClient(mc -> dev.rtmkrptn.modernchat.api.ChatHud.reserved() == 0
                    ? 50 + Math.round(dev.rtmkrptn.modernchat.design.Design.current().separateGap() * (float) mc.options.chatScale().get().doubleValue())
                    : -1);
            check("closed chat moves up by the space asked for and the style's gap", Integer.toString(wantLift),
                    Long.toString(Math.round((bottomBefore - bottomAfter) * chatScale)));
            check("the widget's place lines up with others' messages in this style", "true", Boolean.toString(ctx.computeOnClient(mc ->
                    dev.rtmkrptn.modernchat.api.ChatHud.slot().x() == (4 + dev.rtmkrptn.modernchat.design.Design.current().pinnedX())
                            * (float) mc.options.chatScale().get().doubleValue())));
            ctx.waitTicks(30);
            check("and comes back down", Integer.toString(bottomBefore),
                    Integer.toString(ctx.computeOnClient(mc -> dev.rtmkrptn.modernchat.chat.ChatLayoutState.chatBottom())));

            step("in the player's language (Russian)");
            ctx.runOnClient(mc -> {
                mc.getLanguageManager().setSelected("ru_ru");
                mc.options.languageCode = "ru_ru";
                mc.reloadResourcePacks();
            });
            ctx.waitFor(mc -> net.minecraft.client.resources.language.I18n.get("modernchat.settings.title").startsWith("Настройки")
                    && dev.rtmkrptn.modernchat.compat.Mc.overlay() == null, 2400);
            ctx.waitTicks(5);
            check("coordinates in Russian", "true", Boolean.toString(ctx.computeOnClient(mc ->
                    dev.rtmkrptn.modernchat.coords.CoordinateShare.format(mc)).endsWith("в Верхнем мире")));
            ctx.runOnClient(mc -> dev.rtmkrptn.modernchat.compat.Mc.setScreen(new SettingsScreen(() -> dev.rtmkrptn.modernchat.compat.Mc.setScreen(null))));
            ctx.waitForScreen(SettingsScreen.class);
            ctx.takeScreenshot("modernchat-settings-ru");
            closeScreen(ctx);
            ctx.getInput().pressKey(InputConstants.KEY_J); // chat, with the clipboard popup
            ctx.waitTicks(3);
            ctx.takeScreenshot("modernchat-chat-ru");
            closeScreen(ctx);
            ctx.runOnClient(mc -> {
                mc.getLanguageManager().setSelected("en_us");
                mc.options.languageCode = "en_us";
                mc.reloadResourcePacks();
            });
            ctx.waitFor(mc -> net.minecraft.client.resources.language.I18n.get("modernchat.settings.title").equals("Modern Chat settings")
                    && dev.rtmkrptn.modernchat.compat.Mc.overlay() == null, 2400);

            step("leaving the world and coming back at once");
            ctx.runOnClient(mc -> ChatMessages.setLook("modern"));
            sendChat(ctx, "said before leaving");
            waitForMessage(ctx, "said before leaving");
            closeScreen(ctx);
        }
        try (TestSingleplayerContext again = save.open()) {
            ctx.waitFor(mc -> mc.player != null && mc.level != null);
            ctx.waitTicks(20);
            sendChat(ctx, "said after coming back");
            GuiMessage back = waitForMessage(ctx, "said after coming back");
            closeScreen(ctx);
            check("a message after rejoining starts a card of its own, however soon", "false",
                    Boolean.toString(ChatMessages.meta(back.content()).stacked()));
            ctx.runOnClient(mc -> ChatMessages.restyleAll());
            check("and stays apart when the chat is rebuilt (a change of style)", "false",
                    Boolean.toString(ChatMessages.meta(waitForMessage(ctx, "said after coming back").content()).stacked()));
        }
        System.out.println("[Modern Chat gametest] " + (failures == 0 ? "ALL CHECKS PASSED" : failures + " CHECK(S) FAILED"));
        if (failures > 0) throw new AssertionError(failures + " Modern Chat check(s) failed; see log");
    }

    // ---- helpers ----------------------------------------------------------------------------

    /** Switches picture quality, reloads, and returns the GIF's texture width once it changes (or settles). */
    private static String reloadAt(net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext ctx, String quality) {
        String before = ctx.computeOnClient(mc -> gifFrameWidth());
        ctx.runOnClient(mc -> {
            dev.rtmkrptn.modernchat.config.ModernChatConfig.get().mediaQuality = quality;
            dev.rtmkrptn.modernchat.media.MediaRegistry.reloadAll();
        });
        String now = before;
        for (int i = 0; i < 200 && now.equals(before); i++) {
            ctx.waitTick();
            now = ctx.computeOnClient(mc -> gifFrameWidth());
        }
        return now;
    }

    /** Drags the real mouse across {@code want} in chat and presses Cmd/Ctrl+C. */
    private void dragCopy(ClientGameTestContext ctx, String want, String style, boolean fromRight) {
        String look = style + (fromRight ? " right-to-left" : "");
        String name = look.replace(' ', '-');
        String tag = look;
        ctx.runOnClient(mc -> mc.keyboardHandler.setClipboard("before " + tag));
        // Find want on screen, and drag across it with the real mouse.
        float[] span = ctx.computeOnClient(mc -> {
            for (GuiMessage.Line l : chatLines(mc)) {
                String s = lineText(l);
                int at = s.indexOf(want);
                if (at < 0) continue;
                float[] a = dev.rtmkrptn.modernchat.chat.ChatSelection.screenPoint(l, at);
                float[] b = dev.rtmkrptn.modernchat.chat.ChatSelection.screenPoint(l, at + want.length());
                if (a == null || b == null) continue;
                // Left to right from the padding before the text; or right to left from past the
                // end of the bubble (over its time), the way people select the newest words.
                return fromRight ? new float[]{b[0] + 22f, b[1] + 2f, a[0] + 0.5f, a[1]}
                        : new float[]{a[0] - 4f, a[1] - 3f, b[0] - 0.5f, b[1]};
            }
            return null;
        });
        check(look + ": found the line on screen", "true", Boolean.toString(span != null));
        if (span == null) return;
        double px = ctx.computeOnClient(mc -> mc.getWindow().getScreenWidth() / (double) mc.getWindow().getGuiScaledWidth());
        ctx.getInput().setCursorPos(span[0] * px, span[1] * px);
        ctx.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT); // as the game gets a real left click
        ctx.waitTick();
        ctx.getInput().setCursorPos((span[0] + span[2]) / 2 * px, span[1] * px);
        ctx.waitTick();
        ctx.getInput().setCursorPos(span[2] * px, span[3] * px);
        ctx.waitTick();
        ctx.takeScreenshot("modernchat-select-" + name);
        ctx.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
        ctx.waitTick();
        ctx.runOnClient(mc -> dev.rtmkrptn.modernchat.compat.Mc.screen().keyPressed(
                dev.rtmkrptn.modernchat.compat.Mc.keyEvent(InputConstants.KEY_C, 'c', InputQuirks.EDIT_SHORTCUT_KEY_MODIFIER)));
        ctx.waitTick();
        check(look + ": copied the selection", want, ctx.computeOnClient(mc -> mc.keyboardHandler.getClipboard()));
    }

    @SuppressWarnings("unchecked")
    private static List<GuiMessage.Line> chatLines(net.minecraft.client.Minecraft mc) {
        return ((dev.rtmkrptn.modernchat.mixin.ChatComponentAccessor) dev.rtmkrptn.modernchat.compat.Mc.chat()).modernchat$trimmedMessages();
    }

    private static String lineText(GuiMessage.Line line) {
        StringBuilder sb = new StringBuilder();
        line.content().accept((i, style, cp) -> {
            sb.appendCodePoint(cp);
            return true;
        });
        return sb.toString();
    }

    private static String gifFrameWidth() {
        var frame = dev.rtmkrptn.modernchat.media.MediaRegistry.register(java.net.URI.create(GIF_URL)).currentFrame(64);
        return frame == null ? "0" : String.valueOf(frame.frameWidth());
    }

    private int failures;

    private void check(String name, String want, String got) {
        boolean ok = want.equals(got);
        if (!ok) failures++;
        System.out.println("[Modern Chat gametest] " + (ok ? "ok   " : "FAIL ") + name + (ok ? "" : " — want <" + want + "> got <" + got + ">"));
    }

    private static void step(String name) {
        System.out.println("[Modern Chat gametest] == " + name);
    }

    private static void openChat(ClientGameTestContext ctx) {
        ctx.setScreen(() -> new ChatScreen("", false));
        ctx.waitForScreen(ChatScreen.class);
    }

    private static void closeScreen(ClientGameTestContext ctx) {
        ctx.setScreen(() -> null);
        ctx.waitTick();
    }

    private static void sendChat(ClientGameTestContext ctx, String text) {
        openChat(ctx);
        ctx.getInput().typeChars(text);
        ctx.getInput().pressKey(InputConstants.KEY_RETURN);
    }

    private static String inputValue(ClientGameTestContext ctx) {
        return ctx.computeOnClient(mc -> {
            return ((EditBox) field(ChatScreen.class, "input", dev.rtmkrptn.modernchat.compat.Mc.screen())).getValue();
        });
    }

    @SuppressWarnings("unchecked")
    private static List<GuiMessage> messages(Minecraft mc) {
        return (List<GuiMessage>) field(ChatComponent.class, "allMessages", dev.rtmkrptn.modernchat.compat.Mc.chat());
    }

    private static Object field(Class<?> owner, String name, Object target) {
        try {
            Field f = owner.getDeclaredField(name);
            f.setAccessible(true);
            return f.get(target);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static GuiMessage findMessage(ClientGameTestContext ctx, String needle) {
        return ctx.computeOnClient(mc -> {
            for (GuiMessage m : messages(mc)) if (m.content().getString().contains(needle)) return m;
            return null;
        });
    }

    private static GuiMessage waitlessFind(Minecraft mc, String needle) {
        for (GuiMessage m : messages(mc)) if (m.content().getString().contains(needle)) return m;
        throw new AssertionError("no message with " + needle);
    }

    private static GuiMessage waitForMessage(ClientGameTestContext ctx, String needle) {
        AtomicReference<GuiMessage> found = new AtomicReference<>();
        ctx.waitFor(mc -> {
            for (GuiMessage m : messages(mc)) {
                if (m.content().getString().contains(needle)) {
                    found.set(m);
                    return true;
                }
            }
            return false;
        });
        return found.get();
    }

    /** Opens chat and clicks the message's [Image] marker through ChatScreen's own click handler. */
    private static MediaRef clickMarker(ClientGameTestContext ctx, GuiMessage message) {
        if (!(ctx.computeOnClient(mc -> dev.rtmkrptn.modernchat.compat.Mc.screen()) instanceof ChatScreen)) openChat(ctx);
        return ctx.computeOnClient(mc -> {
            Style marker = markerStyle(message.content());
            if (marker == null) throw new AssertionError("no [Image] marker in: " + message.content().getString());
            boolean handled;
            try {
                Method click = ChatScreen.class.getDeclaredMethod("handleComponentClicked", Style.class, boolean.class);
                click.setAccessible(true);
                handled = (boolean) click.invoke(dev.rtmkrptn.modernchat.compat.Mc.screen(), marker, false);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
            if (!handled) throw new AssertionError("ChatScreen did not handle the marker click");
            return MediaLinks.refFromClick(marker.getClickEvent());
        });
    }

    private static Style markerStyle(Component content) {
        return dev.rtmkrptn.modernchat.compat.Mc.visit(content, (style, text) ->
                MediaLinks.refFromClick(style.getClickEvent()) != null ? Optional.of(style) : Optional.<Style>empty(),
                Style.EMPTY).orElse(null);
    }

    private static int spacerCount(ClientGameTestContext ctx, MediaRef ref) {
        return ctx.computeOnClient(mc -> {
            int n = 0;
            for (Object o : (List<?>) field(ChatComponent.class, "trimmedMessages", dev.rtmkrptn.modernchat.compat.Mc.chat())) {
                if (((GuiMessage.Line) o).content() instanceof MediaSpacer s && s.ref() == ref) n++;
            }
            return n;
        });
    }

    /** Emoji code points (U+1F000 and up) in the message's lines: drawn with the default font, and with the black-and-white one. */
    private static String emojiFonts(net.minecraft.client.Minecraft mc, GuiMessage message) {
        int[] counts = {0, 0};
        for (Object o : (List<?>) field(ChatComponent.class, "trimmedMessages", dev.rtmkrptn.modernchat.compat.Mc.chat())) {
            GuiMessage.Line line = (GuiMessage.Line) o;
            if (line.parent() != message) continue;
            line.content().accept((index, style, cp) -> {
                if (cp < 0x1F000 || cp >= 0xF0000) return true;
                if (style.getFont().equals(dev.rtmkrptn.modernchat.emoji.ColorEmoji.MONO)) counts[1]++;
                else if (style.getFont().equals(net.minecraft.network.chat.FontDescription.DEFAULT)) counts[0]++;
                return true;
            });
        }
        return counts[0] + " in default, " + counts[1] + " in mono";
    }

    /** The text of the chat lines laid out for this message, as the player sees it. */
    /** Colour emoji glyphs in the message's laid-out lines, and whether a \u00A9 is there as text. */
    private static String emojiGlyphs(net.minecraft.client.Minecraft mc, GuiMessage message) {
        int[] glyphs = {0};
        boolean[] copyright = {false};
        List<?> lines = (List<?>) field(ChatComponent.class, "trimmedMessages", dev.rtmkrptn.modernchat.compat.Mc.chat());
        for (Object o : lines) {
            GuiMessage.Line line = (GuiMessage.Line) o;
            if (line.parent() != message) continue;
            line.content().accept((index, style, cp) -> {
                if (style.getFont().equals(dev.rtmkrptn.modernchat.emoji.ColorEmoji.FONT)) glyphs[0]++;
                else if (cp == 0xA9) copyright[0] = true;
                return true;
            });
        }
        return glyphs[0] + "|" + copyright[0];
    }

    private static String visibleText(ClientGameTestContext ctx, GuiMessage message) {
        return ctx.computeOnClient(mc -> {
            StringBuilder out = new StringBuilder();
            List<?> lines = (List<?>) field(ChatComponent.class, "trimmedMessages", dev.rtmkrptn.modernchat.compat.Mc.chat());
            for (Object o : lines) {
                GuiMessage.Line line = (GuiMessage.Line) o;
                if (line.parent() != message || line.content() instanceof MediaSpacer) continue;
                line.content().accept((index, style, cp) -> {
                    out.appendCodePoint(cp);
                    return true;
                });
                out.append('\n');
            }
            return out.toString();
        });
    }

    /** A point in the middle of a drawn picture for {@code url}, in window pixels for the mouse. */
    private static int[] findLinkSpot(ClientGameTestContext ctx, String url) {
        ctx.waitTicks(2);
        int[] spot = ctx.computeOnClient(mc -> {
            for (ChatRenderState.DrawnPicture p : ChatRenderState.drawnPictures()) {
                if (p.link().getClickEvent() instanceof ClickEvent.OpenUrl(java.net.URI uri) && uri.toString().equals(url)) {
                    int scale = mc.getWindow().getGuiScale();
                    return new int[]{Math.round((p.left() + p.right()) / 2 * scale), Math.round((p.top() + p.bottom()) / 2 * scale)};
                }
            }
            return null;
        });
        if (spot == null) throw new AssertionError("no clickable picture for " + url + " found in chat");
        return spot;
    }

    /** A chat message from another player, built the way vanilla builds one. */
    private static void fakePlayerMessage(ClientGameTestContext ctx, String name, String text) {
        ctx.runOnClient(mc -> {
            java.util.UUID id = java.util.UUID.nameUUIDFromBytes(name.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            Component sender = Component.literal(name).withStyle(s -> s.withHoverEvent(new net.minecraft.network.chat.HoverEvent.ShowEntity(
                    new net.minecraft.network.chat.HoverEvent.EntityTooltipInfo(dev.rtmkrptn.modernchat.compat.Mc.playerType(), id, Component.literal(name)))));
            dev.rtmkrptn.modernchat.compat.Mc.chat().addClientSystemMessage(Component.translatable("chat.type.text", sender, Component.literal(text)));
        });
        ctx.waitTick();
    }
}
