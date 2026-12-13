package dev.rtmkrptn.modernchat.gametest;

import dev.rtmkrptn.modernchat.chat.ChatMessages;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * How pictures and GIFs look in chat: a GIF sent on its own, by someone else and by you, and a
 * picture with words. Runs only on its own: {@code MODERNCHAT_TEST=look ./gradlew runClientGameTest}.
 */
public class MediaLookGameTest implements FabricClientGameTest {
    private int failures;

    @Override
    public void runTest(ClientGameTestContext ctx) {
        if (!"look".equals(System.getenv("MODERNCHAT_TEST"))) return;
        try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
            ctx.waitFor(mc -> mc.player != null && mc.level != null);
            ctx.waitTicks(20);
            ctx.runOnClient(mc -> {
                ModrinthShots.pickId(mc, "Mira", "alex");
                ModrinthShots.tabList(mc, "Mira");
            });
            // Tall enough for the whole scene.
            ctx.runOnClient(mc -> mc.options.chatHeightFocused().set(1.0));
            ModrinthShots.say(ctx, "Mira", "look at this " + ModernChatGifs.PNG);
            ModrinthShots.say(ctx, "Mira", "found it");
            ModrinthShots.say(ctx, "Mira", ModrinthShots.CAT_GIF);
            ModrinthShots.send(ctx, ModrinthShots.DIAMOND_GIF);
            ModrinthShots.waitMedia(ctx, ModrinthShots.CAT_GIF);
            ModrinthShots.waitMedia(ctx, ModrinthShots.DIAMOND_GIF);
            ModrinthShots.waitMedia(ctx, ModernChatGifs.PNG);
            check("a GIF sent on its own is nothing but the GIF", "true", alone(ctx, ModrinthShots.CAT_GIF));
            check("so is your own", "true", alone(ctx, ModrinthShots.DIAMOND_GIF));
            check("a picture with words is not", "false", alone(ctx, ModernChatGifs.PNG));
            for (String look : new String[] {"messenger", "modern"}) {
                ctx.runOnClient(mc -> {
                    ChatMessages.setLook(look);
                    ChatMessages.restyleAll();
                });
                ModrinthShots.openChat(ctx);
                ctx.getInput().setCursorPos(0, 0); // no hover popup over the scene
                ctx.waitTicks(10);
                ctx.takeScreenshot("media-look-" + look);
                ModrinthShots.closeScreen(ctx);
            }
        }
        System.out.println("[Media look gametest] " + (failures == 0 ? "ALL CHECKS PASSED" : failures + " CHECK(S) FAILED"));
        if (failures > 0) throw new AssertionError(failures + " media look check(s) failed; see log");
    }

    private static String alone(ClientGameTestContext ctx, String url) {
        return ctx.computeOnClient(mc -> {
            for (net.minecraft.client.multiplayer.chat.GuiMessage m : ((dev.rtmkrptn.modernchat.mixin.ChatComponentAccessor) dev.rtmkrptn.modernchat.compat.Mc.chat()).modernchat$allMessages()) {
                for (var r : dev.rtmkrptn.modernchat.media.MediaLinks.allRefsIn(m.content())) {
                    if (r.uri.toString().equals(url)) {
                        System.out.println("[Media look gametest] parts of " + url + ": " + m.content().getSiblings().size()
                                + " " + m.content().getSiblings().stream().map(c -> "<" + c.getString() + ">").toList()
                                + " meta " + (dev.rtmkrptn.modernchat.chat.ChatMessages.meta(m.content()) != null)
                                + " replaces " + r.replacesLinkText() + " state " + r.state());
                        return String.valueOf(dev.rtmkrptn.modernchat.module.feed.Feed.message(m.content()).alone());
                    }
                }
            }
            return "not found";
        });
    }

    private void check(String name, String want, String got) {
        boolean ok = want.equals(got);
        if (!ok) failures++;
        System.out.println("[Media look gametest] " + (ok ? "ok   " : "FAIL ") + name + (ok ? "" : " — want <" + want + "> got <" + got + ">"));
    }

    /** Pictures the scene links. */
    private static final class ModernChatGifs {
        static final String PNG = "https://upload.wikimedia.org/wikipedia/commons/4/47/PNG_transparency_demonstration_1.png";
    }
}
