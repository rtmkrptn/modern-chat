package dev.rtmkrptn.modernchat.gametest;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.InputConstants;
import dev.rtmkrptn.modernchat.chat.ChatMessages;
import dev.rtmkrptn.modernchat.config.ModernChatConfig;
import dev.rtmkrptn.modernchat.design.Look;
import dev.rtmkrptn.modernchat.design.theme.Themes;
import dev.rtmkrptn.modernchat.media.MediaLinks;
import dev.rtmkrptn.modernchat.media.MediaRef;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.Component;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Staged screenshots for the Modrinth page: friends in a world, talking. Runs only with
 * MODERNCHAT_SHOTS set (then the checks in ModernChatClientGameTest are skipped):
 * {@code MODERNCHAT_SHOTS=1 ./gradlew runClientGameTest}. Pictures land in build/modrinth-shots.
 */
public class ModrinthShots implements FabricClientGameTest {
    static final String DIAMOND_GIF = "https://upload.wikimedia.org/wikipedia/commons/7/7b/The_Dougie_%28animated%29.gif";
    static final String CAT_GIF = "https://upload.wikimedia.org/wikipedia/commons/8/81/Cat_funny_gif.gif";
    static final String FIREWORKS_GIF = "https://upload.wikimedia.org/wikipedia/commons/f/fa/2026_Fireworks_sparkling_McKinney_TX_animated.gif";
    static final String CASTLE_JPG = "https://upload.wikimedia.org/wikipedia/commons/thumb/f/f8/Schloss_Neuschwanstein_2013.jpg/960px-Schloss_Neuschwanstein_2013.jpg";
    static final String CASTLE_PAGE = "https://en.wikipedia.org/wiki/Neuschwanstein_Castle";
    static final int W = 1920, H = 1080;
    static final Path OUT = Path.of("..", "..", "modrinth-shots").toAbsolutePath().normalize();

    @Override
    public void runTest(ClientGameTestContext ctx) {
        if (System.getenv("MODERNCHAT_SHOTS") == null) return;
        ctx.getInput().resizeWindow(W, H);
        try (TestSingleplayerContext sp = ctx.worldBuilder().setUseConsistentSettings(false).adjustSettings(s -> {
            s.setWorldType(s.getNormalPresetList().getFirst());
            s.setSeed(SEED);
            s.setGameMode(net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode.SURVIVAL);
        }).create()) {
            ctx.waitFor(mc -> mc.player != null && mc.level != null);
            ctx.waitTicks(40);
            System.out.println("[shots] window " + ctx.computeOnClient(mc -> mc.getWindow().getWidth() + "x" + mc.getWindow().getHeight()
                    + " screen " + mc.getWindow().getScreenWidth() + "x" + mc.getWindow().getScreenHeight()));
            ctx.runOnClient(mc -> {
                mc.options.guiScale().set(3);
                mc.resizeGui();
                ModernChatConfig c = ModernChatConfig.get();
                c.webPreviewMode = "inline";
                c.antiSpamRepeats = 0;
                c.keepLastMessages = 0;
                c.closedChatSeconds = 600; // the closed chat keeps the talk while the shots are taken
            });
            for (String cmd : new String[]{"difficulty peaceful", "gamemode survival", "weather clear",
                    "gamerule advance_time false", "gamerule advance_weather false", "gamerule spawn_mobs false",
                    "time set 12350", "clear @p", "give @p minecraft:diamond_pickaxe", "give @p minecraft:torch 48",
                    "give @p minecraft:cooked_beef 23", "give @p minecraft:oak_planks 64", "give @p minecraft:spyglass",
                    "give @p minecraft:cobblestone 41", "give @p minecraft:map", "give @p minecraft:water_bucket",
                    "give @p minecraft:oak_log 17"}) {
                sp.getServer().runCommand(cmd);
            }
            // Each friend a different default skin; their chat heads and figures match.
            ctx.runOnClient(mc -> {
                pickId(mc, "Mira", "alex");
                pickId(mc, "TheBjorn", "kai");
                pickId(mc, "kiwi_", "sunny");
                for (String f : IDS.keySet()) tabList(mc, f);
            });

            // ================= A. Village at sunset: planning the evening (hero, styles, appearance)
            int[] v = flat(sp, 0, 0);
            int px = v[0], py = v[1], pz = v[2];
            System.out.println("[shots] village at " + px + " " + py + " " + pz);
            sp.getServer().runCommand("forceload add " + (px - 64) + " " + (pz - 80) + " " + (px + 64) + " " + (pz + 32));
            sp.getServer().runCommand("execute positioned " + px + " " + py + " " + (pz - 30) + " positioned over world_surface run place structure minecraft:village_plains ~ ~ ~");
            ctx.waitTicks(20);
            cmd(sp, "fill " + (px - 5) + " " + py + " " + (pz - 9) + " " + (px + 5) + " " + (py + 4) + " " + (pz + 1) + " air replace #minecraft:replaceable_by_trees");
            cmd(sp, "setblock " + (px - 3) + " " + py + " " + (pz - 5) + " minecraft:oak_fence");
            cmd(sp, "setblock " + (px - 3) + " " + (py + 1) + " " + (pz - 5) + " minecraft:lantern");
            cmd(sp, "setblock " + (px + 3) + " " + py + " " + (pz - 6) + " minecraft:oak_fence");
            cmd(sp, "setblock " + (px + 3) + " " + (py + 1) + " " + (pz - 6) + " minecraft:lantern");
            cmd(sp, "time set 12350");
            cmd(sp, "tp @p " + px + ".5 " + py + " " + pz + ".5 180 10");
            ctx.waitTicks(100);
            mannequinGround(sp, "Mira", px - 0.3, py, pz - 4.4, "minecraft:torch");
            mannequinGround(sp, "TheBjorn", px + 1.5, py, pz - 6.0, "minecraft:diamond_sword");
            mannequinGround(sp, "kiwi_", px + 3.0, py, pz - 4.6, "minecraft:bread");
            ctx.waitTicks(30);
            probe(ctx, "probe-a-village");

            style(ctx, "messenger");
            clear(ctx);
            say(ctx, "Mira", "ok who's coming to the nether tonight");
            say(ctx, "TheBjorn", "me!! bringing fire res");
            say(ctx, "kiwi_", "i'm in but i have like 4 food");
            say(ctx, "Mira", CAT_GIF);
            ctx.waitTicks(10);
            send(ctx, "lmao same. meet at the portal after sunset");
            say(ctx, "TheBjorn", "also we're building this next week " + CASTLE_PAGE);
            waitMedia(ctx, CAT_GIF);
            waitMedia(ctx, CASTLE_PAGE);
            send(ctx, "omg yes 🔥🔥");
            say(ctx, "kiwi_", "the walls alone will take a month");
            ctx.waitTicks(30);
            both(ctx, look -> {
                openChat(ctx);
                ctx.waitTicks(25);
                shot(ctx, "01-village-" + look);
                closeScreen(ctx);
            });
            for (String look : new String[]{"classic", "modern", "messenger"}) {
                style(ctx, look);
                openChat(ctx);
                ctx.waitTicks(30);
                shot(ctx, "02-style-" + look);
                closeScreen(ctx);
            }
            // Appearance: tuning your own colours while the friends wait.
            both(ctx, look -> {
                Look l = look.equals("modern") ? Look.MODERN : Look.MESSENGER;
                ctx.runOnClient(mc -> {
                    var t = Themes.of(l);
                    t.ownSurface = l == Look.MODERN ? "#3A1F5C" : "#6B3FA0";
                    t.accent = "#B07CFF";
                    t.ownTime = "#C9B3F5";
                    t.roundness = l == Look.MODERN ? 3 : 5;
                    Themes.touch(l);
                    dev.rtmkrptn.modernchat.compat.Mc.setScreen(new dev.rtmkrptn.modernchat.screen.ThemeScreen(null));
                });
                ctx.waitTicks(25);
                shot(ctx, "03-appearance-" + look);
                ctx.runOnClient(mc -> {
                    dev.rtmkrptn.modernchat.compat.Mc.setScreen(null);
                    Themes.reset(l);
                });
                ctx.waitTicks(2);
            });
            ctx.waitTick();
            // Settings, Chat tab, over the same evening.
            both(ctx, look -> {
                ctx.getInput().setCursorPos(W - 4, H - 4); // no tooltip under the pointer
                ctx.runOnClient(mc -> dev.rtmkrptn.modernchat.compat.Mc.setScreen(new dev.rtmkrptn.modernchat.screen.SettingsScreen(() -> dev.rtmkrptn.modernchat.compat.Mc.setScreen(null))));
                ctx.waitForScreen(dev.rtmkrptn.modernchat.screen.SettingsScreen.class);
                ctx.waitTicks(15);
                shot(ctx, "12-village-settings-" + look);
                closeScreen(ctx);
            });
            cmd(sp, "kill @e[type=minecraft:mannequin]");

            // ================= B. A deepslate tunnel: you strike diamonds and send a GIF
            int bx = px + 160, bz = pz;
            cmd(sp, "forceload add " + (bx - 16) + " " + (bz - 16) + " " + (bx + 16) + " " + (bz + 16));
            ctx.waitTicks(20);
            cmd(sp, "fill " + (bx - 5) + " -50 " + (bz - 10) + " " + (bx + 5) + " -40 " + (bz + 6) + " minecraft:deepslate");
            cmd(sp, "fill " + (bx - 1) + " -46 " + (bz - 5) + " " + (bx + 1) + " -44 " + (bz + 5) + " minecraft:air");
            for (String b : new String[]{
                    // the vein at the end of the tunnel, and a bit in the right wall
                    (bx - 1) + " -46 " + (bz - 6) + " minecraft:deepslate_diamond_ore",
                    (bx) + " -46 " + (bz - 6) + " minecraft:deepslate_diamond_ore",
                    (bx) + " -45 " + (bz - 6) + " minecraft:deepslate_diamond_ore",
                    (bx + 1) + " -45 " + (bz - 6) + " minecraft:deepslate_diamond_ore",
                    (bx + 2) + " -46 " + (bz - 4) + " minecraft:deepslate_diamond_ore",
                    (bx + 2) + " -45 " + (bz - 5) + " minecraft:deepslate_diamond_ore",
                    // ordinary rock around it
                    (bx - 2) + " -45 " + (bz - 2) + " minecraft:tuff",
                    (bx - 2) + " -46 " + (bz - 1) + " minecraft:tuff",
                    (bx - 2) + " -44 " + (bz + 1) + " minecraft:deepslate_iron_ore",
                    (bx + 2) + " -44 " + (bz) + " minecraft:cobbled_deepslate",
                    (bx + 2) + " -46 " + (bz + 2) + " minecraft:deepslate_coal_ore",
                    (bx) + " -43 " + (bz - 3) + " minecraft:tuff",
                    (bx + 1) + " -43 " + (bz + 1) + " minecraft:gravel",
                    (bx - 1) + " -47 " + (bz + 1) + " minecraft:cobbled_deepslate",
                    (bx - 1) + " -45 " + (bz + 2) + " minecraft:wall_torch[facing=east]",
                    (bx + 1) + " -45 " + (bz - 3) + " minecraft:wall_torch[facing=west]",
                    (bx - 1) + " -45 " + (bz - 4) + " minecraft:wall_torch[facing=east]",
                    (bx + 1) + " -45 " + (bz + 3) + " minecraft:wall_torch[facing=west]",
                    (bx - 1) + " -46 " + (bz - 5) + " minecraft:lantern",
                    // invisible light, as the torch glow reads in a real game with smooth lighting
                    (bx) + " -44 " + (bz - 4) + " minecraft:light[level=15]",
                    (bx) + " -44 " + (bz - 1) + " minecraft:light[level=14]",
                    (bx) + " -44 " + (bz + 2) + " minecraft:light[level=12]"}) {
                cmd(sp, "setblock " + b);
            }
            cmd(sp, "summon minecraft:item " + bx + ".3 -46 " + (bz - 3) + ".6 {Item:{id:\"minecraft:diamond\",count:3},PickupDelay:32767s}");
            cmd(sp, "summon minecraft:item " + bx + ".8 -46 " + (bz - 3) + ".2 {Item:{id:\"minecraft:cobbled_deepslate\",count:5},PickupDelay:32767s}");
            ctx.runOnClient(mc -> mc.options.gamma().set(1.0)); // "Bright", as most people mine
            cmd(sp, "tp @p " + bx + ".5 -46 " + (bz + 1) + ".2 180 9");
            ctx.waitTicks(80);
            probe(ctx, "probe-b-mine");

            style(ctx, "messenger");
            clear(ctx);
            say(ctx, "Mira", "anyone got spare diamonds? my pick is dying");
            say(ctx, "TheBjorn", "nope, been strip mining for an hour");
            send(ctx, DIAMOND_GIF);
            waitMedia(ctx, DIAMOND_GIF);
            send(ctx, "FOUND A VEIN 💎💎 like 7 of them");
            say(ctx, "TheBjorn", "NO WAY");
            say(ctx, "kiwi_", "coords?? 👀");
            say(ctx, "Mira", "share or i'm telling everyone about the creeper thing");
            ctx.waitTicks(25);
            both(ctx, look -> {
                openChat(ctx);
                ctx.waitTicks(25);
                shot(ctx, "05-mine-gif-" + look);
                ctx.getInput().typeChars("bring torches, it's dark down here :pi");
                ctx.waitTicks(20);
                shot(ctx, "07-mine-emoji-suggest-" + look);
                closeScreen(ctx);
            });
            String giphy = System.getenv("MODERNCHAT_GIPHY_KEY");
            if (giphy != null && !giphy.isBlank()) {
                try {
                    ctx.runOnClient(mc -> ModernChatConfig.get().giphyApiKey = giphy.trim());
                    both(ctx, look -> {
                        openChat(ctx);
                        ctx.clickScreenButton("Emoji");
                        ctx.waitTicks(3);
                        ctx.runOnClient(mc -> dev.rtmkrptn.modernchat.chat.EmojiPopup.current().setMode(dev.rtmkrptn.modernchat.chat.EmojiPopup.Mode.GIFS));
                        ctx.waitTicks(3);
                        ctx.getInput().typeChars("minecraft diamond");
                        ctx.waitTicks(160); // the search, then the thumbnails
                        shot(ctx, "10-mine-gif-search-" + look);
                        closeScreen(ctx);
                    });
                } finally {
                    ctx.runOnClient(mc -> {
                        ModernChatConfig.get().giphyApiKey = "";
                        ModernChatConfig.save();
                    });
                }
            }

            ctx.runOnClient(mc -> mc.options.gamma().set(0.5));

            // ================= C. The castle walls at dusk: done, fireworks
            int[] c = flat(sp, -220, 0);
            int cx = c[0], cy = c[1], cz = c[2];
            System.out.println("[shots] castle at " + cx + " " + cy + " " + cz);
            cmd(sp, "forceload add " + (cx - 32) + " " + (cz - 40) + " " + (cx + 32) + " " + (cz + 16));
            ctx.waitTicks(20);
            level(sp, cx - 18, cy, cz - 22, cx + 18, cz + 4);
            cmd(sp, "fill " + (cx - 12) + " " + cy + " " + (cz - 12) + " " + (cx + 12) + " " + (cy + 6) + " " + (cz - 11) + " minecraft:white_concrete");
            for (int x = -12; x <= 12; x += 2) cmd(sp, "setblock " + (cx + x) + " " + (cy + 7) + " " + (cz - 11) + " minecraft:white_concrete");
            for (int side : new int[]{-1, 1}) {
                int tx = cx + side * 13;
                cmd(sp, "fill " + (tx - 2) + " " + cy + " " + (cz - 14) + " " + (tx + 2) + " " + (cy + 11) + " " + (cz - 10) + " minecraft:white_concrete");
                cmd(sp, "fill " + (tx - 2) + " " + (cy + 12) + " " + (cz - 14) + " " + (tx + 2) + " " + (cy + 12) + " " + (cz - 10) + " minecraft:blue_terracotta");
                cmd(sp, "fill " + (tx - 1) + " " + (cy + 13) + " " + (cz - 13) + " " + (tx + 1) + " " + (cy + 13) + " " + (cz - 11) + " minecraft:blue_terracotta");
                cmd(sp, "setblock " + tx + " " + (cy + 14) + " " + (cz - 12) + " minecraft:blue_terracotta");
                cmd(sp, "setblock " + tx + " " + (cy + 8) + " " + (cz - 9) + " minecraft:wall_torch[facing=south]");
            }
            cmd(sp, "fill " + (cx - 1) + " " + cy + " " + (cz - 12) + " " + (cx + 1) + " " + (cy + 3) + " " + (cz - 11) + " minecraft:air");
            cmd(sp, "fill " + (cx - 1) + " " + cy + " " + (cz - 12) + " " + (cx + 1) + " " + (cy + 3) + " " + (cz - 12) + " minecraft:spruce_planks");
            cmd(sp, "setblock " + (cx - 4) + " " + (cy + 3) + " " + (cz - 10) + " minecraft:wall_torch[facing=south]");
            cmd(sp, "setblock " + (cx + 4) + " " + (cy + 3) + " " + (cz - 10) + " minecraft:wall_torch[facing=south]");
            cmd(sp, "fill " + (cx + 16) + " " + cy + " " + (cz - 13) + " " + (cx + 16) + " " + (cy + 9) + " " + (cz - 13) + " minecraft:scaffolding");
            cmd(sp, "setblock " + (cx + 6) + " " + cy + " " + (cz - 6) + " minecraft:chest[facing=south]");
            cmd(sp, "setblock " + (cx + 7) + " " + cy + " " + (cz - 6) + " minecraft:white_concrete");
            cmd(sp, "time set 12150");
            cmd(sp, "tp @p " + cx + ".5 " + cy + " " + (cz + 1) + ".5 180 -21");
            ctx.waitTicks(100);
            mannequinAt(sp, "Mira", cx - 2.5, cy + 7, cz - 10.5, "minecraft:white_concrete");
            mannequinAt(sp, "TheBjorn", cx + 1.5, cy + 7, cz - 10.5, "minecraft:firework_rocket");
            mannequinAt(sp, "kiwi_", cx + 5.5, cy + 7, cz - 10.5, "minecraft:diamond_pickaxe");
            ctx.waitTicks(30);
            probe(ctx, "probe-c-castle");

            style(ctx, "modern");
            clear(ctx);
            ctx.runOnClient(mc -> {
                for (Look l : new Look[]{Look.MODERN, Look.MESSENGER}) {
                    Themes.of(l).heightClosed = 180; // room for the picture and the GIF in the closed chat
                    Themes.touch(l);
                }
            });
            say(ctx, "TheBjorn", "reference pic for the towers " + CASTLE_JPG);
            say(ctx, "Mira", "we need way more white concrete lol");
            say(ctx, "kiwi_", "WE FINALLY FINISHED THE WALLS");
            say(ctx, "kiwi_", FIREWORKS_GIF);
            waitMedia(ctx, CASTLE_JPG);
            waitMedia(ctx, FIREWORKS_GIF);
            send(ctx, "lets gooo 🎉");
            ctx.waitTicks(20);
            both(ctx, look -> {
                ctx.waitTicks(40);
                fireworks(sp, cx, cy, cz);
                ctx.waitTicks(31);
                shot(ctx, "04-castle-media-" + look);
                ctx.waitTicks(40);
                openChat(ctx);
                ctx.getInput().typeChars("this looks insane ");
                ctx.clickScreenButton("Emoji");
                ctx.waitTicks(10);
                fireworks(sp, cx, cy, cz);
                ctx.waitTicks(31);
                shot(ctx, "06-castle-emoji-picker-" + look);
                closeScreen(ctx);
            });
            // "On hover": the link stays a link; pointing at it shows the picture.
            ctx.runOnClient(mc -> {
                ModernChatConfig.get().mediaMode = "hover";
                dev.rtmkrptn.modernchat.media.MediaLinks.onModeChanged();
            });
            clear(ctx);
            say(ctx, "kiwi_", "WE FINALLY FINISHED THE WALLS");
            say(ctx, "Mira", "towers next. like this? " + CASTLE_JPG);
            say(ctx, "TheBjorn", "taller. way taller");
            both(ctx, look -> {
                ctx.getInput().setCursorPos(0, 0);
                openChat(ctx);
                ctx.waitTicks(5);
                float[] at = ctx.computeOnClient(mc -> {
                    for (GuiMessage.Line l : ((dev.rtmkrptn.modernchat.mixin.ChatComponentAccessor) dev.rtmkrptn.modernchat.compat.Mc.chat()).modernchat$trimmedMessages()) {
                        StringBuilder sb = new StringBuilder();
                        l.content().accept((i, style, cp) -> {
                            sb.appendCodePoint(cp);
                            return true;
                        });
                        int i = sb.indexOf("upload.wiki");
                        if (i >= 0) return dev.rtmkrptn.modernchat.chat.ChatSelection.screenPoint(l, i + 6);
                    }
                    return null;
                });
                if (at == null) throw new AssertionError("hover link not on screen");
                double k = ctx.computeOnClient(mc -> mc.getWindow().getScreenWidth() / (double) mc.getWindow().getGuiScaledWidth());
                ctx.getInput().setCursorPos((at[0] + 1) * k, (at[1] + 4) * k);
                ctx.waitFor(mc -> dev.rtmkrptn.modernchat.chat.MediaPreview.shown() != null, 20 * 30);
                fireworks(sp, cx, cy, cz);
                ctx.waitTicks(31);
                shot(ctx, "11-castle-hover-preview-" + look);
                closeScreen(ctx);
            });
            ctx.getInput().setCursorPos(0, 0);
            ctx.runOnClient(mc -> {
                ModernChatConfig.get().mediaMode = "inline";
                dev.rtmkrptn.modernchat.media.MediaLinks.onModeChanged();
                Themes.reset(Look.MODERN);
                Themes.reset(Look.MESSENGER);
            });
            cmd(sp, "kill @e[type=minecraft:mannequin]");

            // ================= D. A fresh nether portal: copying the other side's coords
            int[] d = flat(sp, 0, 220);
            int dx = d[0], dy = d[1], dz = d[2];
            System.out.println("[shots] portal at " + dx + " " + dy + " " + dz);
            cmd(sp, "forceload add " + (dx - 32) + " " + (dz - 40) + " " + (dx + 32) + " " + (dz + 16));
            ctx.waitTicks(20);
            level(sp, dx - 10, dy, dz - 14, dx + 10, dz + 4);
            cmd(sp, "fill " + (dx - 2) + " " + dy + " " + (dz - 7) + " " + (dx + 1) + " " + (dy + 4) + " " + (dz - 7) + " minecraft:obsidian");
            cmd(sp, "fill " + (dx - 1) + " " + (dy + 1) + " " + (dz - 7) + " " + dx + " " + (dy + 3) + " " + (dz - 7) + " minecraft:nether_portal[axis=x]");
            cmd(sp, "fill " + (dx - 3) + " " + (dy - 1) + " " + (dz - 8) + " " + (dx + 2) + " " + (dy - 1) + " " + (dz - 5) + " minecraft:cobblestone");
            cmd(sp, "setblock " + (dx - 3) + " " + dy + " " + (dz - 6) + " minecraft:netherrack");
            cmd(sp, "setblock " + (dx - 3) + " " + (dy + 1) + " " + (dz - 6) + " minecraft:lantern");
            cmd(sp, "setblock " + (dx + 3) + " " + dy + " " + (dz - 6) + " minecraft:chest[facing=west]");
            cmd(sp, "time set 12900");
            cmd(sp, "tp @p " + dx + ".0 " + dy + " " + (dz + 1) + ".5 180 4");
            ctx.waitTicks(100);
            mannequinGround(sp, "TheBjorn", dx + 2.4, dy, dz - 4.4, "minecraft:flint_and_steel");
            mannequinGround(sp, "kiwi_", dx - 2.6, dy, dz - 3.6, "minecraft:golden_sword");
            ctx.waitTicks(30);
            probe(ctx, "probe-d-portal");

            style(ctx, "messenger");
            clear(ctx);
            say(ctx, "TheBjorn", "portal's lit 🔥 who's going first");
            say(ctx, "kiwi_", "not me, last time i spawned in lava");
            say(ctx, "Mira", "already here. nether side is at 19 70 -6, follow the torches");
            ctx.waitTicks(20);
            both(ctx, look -> {
                openChat(ctx);
                ctx.waitTicks(20);
                dragSelect(ctx, "19 70 -6");
                ctx.runOnClient(mc -> dev.rtmkrptn.modernchat.compat.Mc.screen().keyPressed(dev.rtmkrptn.modernchat.compat.Mc.keyEvent(
                        InputConstants.KEY_C, 'c', net.minecraft.client.input.InputQuirks.EDIT_SHORTCUT_KEY_MODIFIER)));
                ctx.waitTicks(3);
                shot(ctx, "09-portal-select-copy-" + look);
                closeScreen(ctx);
                ctx.runOnClient(mc -> dev.rtmkrptn.modernchat.chat.ChatSelection.clear());
            });
            send(ctx, "omw, bring the fire res Bjorn");

            // Clipboard history: only staged text; the system clipboard first gets the newest entry.
            ctx.runOnClient(mc -> mc.keyboardHandler.setClipboard("19 70 -6"));
            ctx.waitTicks(5);
            ctx.runOnClient(mc -> {
                dev.rtmkrptn.modernchat.clipboard.ClipboardHistory.clear();
                for (String s : new String[]{"seed 8091867987493326313", CASTLE_PAGE,
                        "shopping list: 3 stacks white concrete, 2 stacks deepslate tiles, glass panes",
                        "diamonds -1340 -45 212", "19 70 -6"}) {
                    dev.rtmkrptn.modernchat.clipboard.ClipboardHistory.onSetClipboard(s);
                }
            });
            ctx.waitTicks(5);
            both(ctx, look -> {
                openChat(ctx);
                ctx.clickScreenButton("Clipboard");
                ctx.waitTicks(15);
                String top = ctx.computeOnClient(mc -> String.join(" | ", dev.rtmkrptn.modernchat.clipboard.ClipboardHistory.entries()));
                System.out.println("[shots] clipboard " + top);
                if (!top.startsWith("19 70 -6 | diamonds")) throw new AssertionError("clipboard has more than the staged text");
                shot(ctx, "08-portal-clipboard-" + look);
                closeScreen(ctx);
            });

            // ================= E. The wheat farm in the morning: your own buttons
            int[] e = flat(sp, 220, 0);
            int ex = e[0], ey = e[1], ez = e[2];
            System.out.println("[shots] farm at " + ex + " " + ey + " " + ez);
            cmd(sp, "forceload add " + (ex - 32) + " " + (ez - 40) + " " + (ex + 32) + " " + (ez + 16));
            ctx.waitTicks(20);
            level(sp, ex - 12, ey, ez - 18, ex + 12, ez + 4);
            // Two plots of ripe wheat, a water channel between them, a fence round it all.
            cmd(sp, "fill " + (ex - 9) + " " + (ey - 1) + " " + (ez - 15) + " " + (ex + 9) + " " + (ey - 1) + " " + (ez - 3) + " minecraft:farmland[moisture=7]");
            cmd(sp, "fill " + (ex - 9) + " " + ey + " " + (ez - 15) + " " + (ex + 9) + " " + ey + " " + (ez - 3) + " minecraft:wheat[age=7]");
            cmd(sp, "fill " + ex + " " + (ey - 1) + " " + (ez - 15) + " " + ex + " " + (ey - 1) + " " + (ez - 3) + " minecraft:water");
            cmd(sp, "fill " + ex + " " + ey + " " + (ez - 15) + " " + ex + " " + ey + " " + (ez - 3) + " minecraft:air");
            cmd(sp, "fill " + (ex - 10) + " " + ey + " " + (ez - 16) + " " + (ex + 10) + " " + ey + " " + (ez - 16) + " minecraft:oak_fence");
            cmd(sp, "fill " + (ex - 10) + " " + ey + " " + (ez - 16) + " " + (ex - 10) + " " + ey + " " + (ez - 2) + " minecraft:oak_fence");
            cmd(sp, "fill " + (ex + 10) + " " + ey + " " + (ez - 16) + " " + (ex + 10) + " " + ey + " " + (ez - 2) + " minecraft:oak_fence");
            cmd(sp, "setblock " + (ex - 7) + " " + ey + " " + (ez - 1) + " minecraft:composter[level=5]");
            cmd(sp, "setblock " + (ex + 7) + " " + ey + " " + (ez - 1) + " minecraft:barrel[facing=up]");
            cmd(sp, "kill @e[type=item]"); // seeds dropped while the field was laid out
            cmd(sp, "time set 1500");
            cmd(sp, "tp @p " + ex + ".5 " + (ey + 1) + " " + (ez + 1) + ".5 180 22");
            ctx.waitTicks(100);
            mannequinGround(sp, "Mira", ex - 4.5, ey, ez - 9.5, "minecraft:iron_hoe");
            ctx.waitTicks(30);
            probe(ctx, "probe-e-farm");

            // Your own buttons: home and the farm on a server with those commands, and a quick reply.
            String dmButton = ctx.computeOnClient(mc -> {
                ModernChatConfig config = ModernChatConfig.get();
                config.inputBar = null;
                config.customButtons.clear();
                dev.rtmkrptn.modernchat.module.input.CustomActions.sync();
                String home = ownButton("Home", "🏠", "/home", true);
                String farm = ownButton("Farm", "🌾", "/warp farm", true);
                String gg = ownButton("gg", "👋", "gg wp!", true);
                String dm = ownButton("DM", "💬", "/msg ", false);
                dev.rtmkrptn.modernchat.module.input.InputActions.putInBar(home, 0);
                dev.rtmkrptn.modernchat.module.input.InputActions.putInBar(farm, 1);
                // Some wait in the shade.
                for (String id : new String[] {gg, dm, dev.rtmkrptn.modernchat.module.input.BuiltInActions.COORDS}) {
                    dev.rtmkrptn.modernchat.module.input.InputActions.takeFromBar(id);
                }
                dev.rtmkrptn.modernchat.module.input.InputActions.setShortcut(home,
                        new dev.rtmkrptn.modernchat.module.input.Shortcut(InputConstants.KEY_H, false, true, false));
                return dm;
            });
            style(ctx, "messenger");
            clear(ctx);
            say(ctx, "Mira", "wheat's ripe 🌾 come help, i'm at the farm");
            say(ctx, "TheBjorn", "one sec, dropping stuff at home");
            send(ctx, "here! left side is mine");
            ctx.waitTicks(20);
            both(ctx, look -> {
                openChat(ctx);
                ctx.getInput().setCursorPos(0, 0);
                ctx.clickScreenButton("More");
                ctx.waitTicks(15);
                shot(ctx, "13-farm-bar-" + look);
                closeScreen(ctx);
            });
            both(ctx, look -> {
                ctx.setScreen(() -> new dev.rtmkrptn.modernchat.module.input.ActionScreen(dmButton,
                        () -> dev.rtmkrptn.modernchat.compat.Mc.setScreen(null)));
                ctx.waitTicks(5);
                ctx.runOnClient(mc -> {
                    var screen = dev.rtmkrptn.modernchat.compat.Mc.screen();
                    var text = (net.minecraft.client.gui.components.EditBox) screen.children().stream()
                            .filter(w -> w instanceof net.minecraft.client.gui.components.EditBox).findFirst().orElseThrow();
                    screen.setFocused(text);
                    text.setValue("/msg ");
                });
                ctx.getInput().setCursorPos(0, 0);
                ctx.waitTicks(15);
                shot(ctx, "14-farm-button-" + look);
                closeScreen(ctx);
            });
        }
    }

    /** One of your own buttons, in the bar's list; returns its id. */
    static String ownButton(String label, String icon, String text, boolean sendAtOnce) {
        var b = dev.rtmkrptn.modernchat.module.input.CustomActions.create();
        b.label = label;
        b.icon = icon;
        b.text = text;
        b.send = sendAtOnce;
        ModernChatConfig.get().knownActions.add(b.id);
        dev.rtmkrptn.modernchat.module.input.CustomActions.save(b);
        return b.id;
    }

    // ---- staging ----

    /** The same moment in Modern and in Messenger. */
    static void both(ClientGameTestContext ctx, java.util.function.Consumer<String> take) {
        for (String look : new String[]{"modern", "messenger"}) {
            style(ctx, look);
            take.accept(look);
        }
    }

    /** Flat grass from x0,z0 to x1,z1 with its surface at y; nothing standing on it. */
    static void level(TestSingleplayerContext sp, int x0, int y, int z0, int x1, int z1) {
        cmd(sp, "fill " + x0 + " " + y + " " + z0 + " " + x1 + " " + (y + 16) + " " + z1 + " minecraft:air");
        cmd(sp, "fill " + x0 + " " + (y - 1) + " " + z0 + " " + x1 + " " + (y - 1) + " " + z1 + " minecraft:grass_block");
        cmd(sp, "fill " + x0 + " " + (y - 4) + " " + z0 + " " + x1 + " " + (y - 2) + " " + z1 + " minecraft:dirt replace #minecraft:replaceable");
    }

    static void cmd(TestSingleplayerContext sp, String command) {
        sp.getServer().runCommand(command);
    }

    static void probe(ClientGameTestContext ctx, String name) {
        ctx.takeScreenshot(TestScreenshotOptions.of(name).withSize(W / 2, H / 2).withDestinationDir(OUT.resolve("probes")).disableCounterPrefix());
    }

    /** Flat dry grass near (ox, oz) from the nearest plains, as x, y, z. */
    static int[] flat(TestSingleplayerContext sp, int ox, int oz) {
        return sp.getServer().computeOnServer(server -> {
            var level = server.overworld();
            var found = level.findClosestBiome3d(h -> h.is(net.minecraft.world.level.biome.Biomes.PLAINS),
                    new net.minecraft.core.BlockPos(ox, 64, oz), 6400, 32, 64);
            int cx = found == null ? ox : found.getFirst().getX(), cz = found == null ? oz : found.getFirst().getZ();
            for (int r = 0; r <= 24; r++) {
                for (int i = -r; i <= r; i++) {
                    for (int[] d : new int[][]{{i, -r}, {i, r}, {-r, i}, {r, i}}) {
                        int x = cx + d[0] * 24, z = cz + d[1] * 24;
                        int y = flatGrass(level, x, z);
                        if (y != Integer.MIN_VALUE) return new int[]{x, y, z};
                    }
                }
            }
            return new int[]{cx, level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx, cz), cz};
        });
    }

    static void mannequinGround(TestSingleplayerContext sp, String name, double x, double y, double z, String item) {
        summonMannequin(sp, name, String.format(java.util.Locale.ROOT,
                "execute positioned %.2f %.2f %.2f positioned over motion_blocking_no_leaves run summon minecraft:mannequin ~ ~ ~", x, y, z), item);
    }

    static void mannequinAt(TestSingleplayerContext sp, String name, double x, double y, double z, String item) {
        summonMannequin(sp, name, String.format(java.util.Locale.ROOT, "summon minecraft:mannequin %.2f %.2f %.2f", x, y, z), item);
    }

    static void summonMannequin(TestSingleplayerContext sp, String name, String summon, String item) {
        sp.getServer().runCommand(summon + " {profile:{id:" + intArray(id(name)) + "},CustomName:\"" + name
                + "\",CustomNameVisible:1b,hide_description:1b,equipment:{mainhand:{id:\"" + item + "\"}}}");
        sp.getServer().runCommand("execute as @e[type=minecraft:mannequin,name=" + name + "] at @s run rotate @s facing entity @p eyes");
    }

    /** Three rockets from behind the walls, timed to burst about 26 ticks later. */
    static void fireworks(TestSingleplayerContext sp, int cx, int cy, int cz) {
        int[][] at = {{-7, 0xFFD23F, 0xFFFFFF}, {0, 0x2EA8FF, 0xB07CFF}, {8, 0xFF5A5F, 0xFFD23F}};
        for (int[] a : at) {
            sp.getServer().runCommand("summon minecraft:firework_rocket " + (cx + a[0]) + " " + (cy + 6) + " " + (cz - 18)
                    + " {LifeTime:26,FireworksItem:{id:\"minecraft:firework_rocket\",count:1,components:{\"minecraft:fireworks\":{flight_duration:2,explosions:[{shape:\"large_ball\",colors:[I;"
                    + a[1] + "," + a[2] + "],has_twinkle:true,has_trail:true}]}}}}");
        }
    }

    /** Drags across {@code want} in the open chat with the real mouse. */
    static void dragSelect(ClientGameTestContext ctx, String want) {
        float[] span = ctx.computeOnClient(mc -> {
            for (GuiMessage.Line l : ((dev.rtmkrptn.modernchat.mixin.ChatComponentAccessor) dev.rtmkrptn.modernchat.compat.Mc.chat()).modernchat$trimmedMessages()) {
                StringBuilder sb = new StringBuilder();
                l.content().accept((i, style, cp) -> {
                    sb.appendCodePoint(cp);
                    return true;
                });
                int at = sb.indexOf(want);
                if (at < 0) continue;
                float[] a = dev.rtmkrptn.modernchat.chat.ChatSelection.screenPoint(l, at);
                float[] b = dev.rtmkrptn.modernchat.chat.ChatSelection.screenPoint(l, at + want.length());
                if (a == null || b == null) continue;
                return new float[]{a[0] - 0.5f, a[1], b[0] - 0.5f, b[1]};
            }
            return null;
        });
        if (span == null) throw new AssertionError("not on screen: " + want);
        double k = ctx.computeOnClient(mc -> mc.getWindow().getScreenWidth() / (double) mc.getWindow().getGuiScaledWidth());
        ctx.getInput().setCursorPos(span[0] * k, span[1] * k);
        ctx.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
        ctx.waitTick();
        ctx.getInput().setCursorPos((span[0] + span[2]) / 2 * k, span[1] * k);
        ctx.waitTick();
        ctx.getInput().setCursorPos(span[2] * k, span[3] * k);
        ctx.waitTick();
        ctx.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
        ctx.waitTick();
        ctx.getInput().setCursorPos(W * 0.62, H * 0.3); // the pointer out of the way
    }

    /** The surface height at x,z if everything from 4 blocks behind to 44 ahead (north) is dry grass within 2 blocks of it. */
    static int flatGrass(net.minecraft.server.level.ServerLevel level, int x, int z) {
        int y0 = Integer.MIN_VALUE;
        for (int dz = 4; dz >= -44; dz -= 4) {
            for (int dx = -10; dx <= 10; dx += 5) {
                int bx = x + dx, bz = z + dz;
                level.getChunk(bx >> 4, bz >> 4);
                int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz);
                var ground = level.getBlockState(new net.minecraft.core.BlockPos(bx, y - 1, bz));
                if (!ground.is(net.minecraft.world.level.block.Blocks.GRASS_BLOCK)) return Integer.MIN_VALUE;
                if (y0 == Integer.MIN_VALUE) y0 = y;
                else if (Math.abs(y - y0) > 2) return Integer.MIN_VALUE;
            }
        }
        level.getChunk(x >> 4, z >> 4);
        return level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
    }

    static final String SEED = "modernchat";
    static final Map<String, UUID> IDS = new java.util.LinkedHashMap<>();

    static UUID id(String name) {
        UUID u = IDS.get(name);
        return u != null ? u : UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8));
    }

    /** An id for {@code name} whose default skin is {@code skin} (alex, kai, sunny, ...). */
    static void pickId(Minecraft mc, String name, String skin) {
        for (int k = 0; k < 10000; k++) {
            UUID u = UUID.nameUUIDFromBytes((name + "#" + k).getBytes(StandardCharsets.UTF_8));
            if (net.minecraft.client.resources.DefaultPlayerSkin.get(u).toString().contains("/" + skin)) {
                IDS.put(name, u);
                return;
            }
        }
        IDS.put(name, UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8)));
    }

    /** A friend in the tab list, so their messages get their head. */
    @SuppressWarnings("unchecked")
    static void tabList(Minecraft mc, String name) {
        try {
            ClientPacketListener c = mc.getConnection();
            PlayerInfo info = new PlayerInfo(new GameProfile(id(name), name), false);
            var map = ClientPacketListener.class.getDeclaredField("playerInfoMap");
            map.setAccessible(true);
            ((Map<UUID, PlayerInfo>) map.get(c)).put(id(name), info);
            var listed = ClientPacketListener.class.getDeclaredField("listedPlayers");
            listed.setAccessible(true);
            ((Set<PlayerInfo>) listed.get(c)).add(info);
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
    }

    static String intArray(UUID u) {
        long m = u.getMostSignificantBits(), l = u.getLeastSignificantBits();
        return "[I;" + (int) (m >> 32) + "," + (int) m + "," + (int) (l >> 32) + "," + (int) l + "]";
    }

    static void style(ClientGameTestContext ctx, String look) {
        ctx.runOnClient(mc -> {
            ChatMessages.setLook(look);
            ChatMessages.restyleAll();
        });
        ctx.waitTicks(2);
    }

    static void clear(ClientGameTestContext ctx) {
        ctx.runOnClient(mc -> dev.rtmkrptn.modernchat.compat.Mc.chat().clearMessages(false));
        ctx.waitTick();
    }

    static void say(ClientGameTestContext ctx, String name, String text) {
        ctx.runOnClient(mc -> {
            Component sender = Component.literal(name).withStyle(s -> s.withHoverEvent(new net.minecraft.network.chat.HoverEvent.ShowEntity(
                    new net.minecraft.network.chat.HoverEvent.EntityTooltipInfo(dev.rtmkrptn.modernchat.compat.Mc.playerType(), id(name), Component.literal(name)))));
            dev.rtmkrptn.modernchat.compat.Mc.chat().addClientSystemMessage(Component.translatable("chat.type.text", sender, Component.literal(text)));
        });
        ctx.waitTicks(6);
    }

    static void send(ClientGameTestContext ctx, String text) {
        openChat(ctx);
        ctx.getInput().typeChars(text);
        ctx.getInput().pressKey(InputConstants.KEY_RETURN);
        ctx.waitTicks(8);
        closeScreen(ctx);
    }

    static void waitMedia(ClientGameTestContext ctx, String url) {
        ctx.waitFor(mc -> {
            for (GuiMessage m : ((dev.rtmkrptn.modernchat.mixin.ChatComponentAccessor) dev.rtmkrptn.modernchat.compat.Mc.chat()).modernchat$allMessages()) {
                for (MediaRef r : MediaLinks.allRefsIn(m.content())) {
                    if (r.uri.toString().equals(url) || r.uri.toString().startsWith(url)) {
                        return r.state() == MediaRef.State.READY || r.state() == MediaRef.State.FAILED;
                    }
                }
            }
            return false;
        }, 20 * 60);
        ctx.waitTicks(5);
    }

    static void openChat(ClientGameTestContext ctx) {
        ctx.setScreen(() -> new ChatScreen("", false));
        ctx.waitForScreen(ChatScreen.class);
    }

    static void closeScreen(ClientGameTestContext ctx) {
        ctx.setScreen(() -> null);
        ctx.waitTick();
    }

    static void shot(ClientGameTestContext ctx, String name) {
        ctx.takeScreenshot(TestScreenshotOptions.of(name).withSize(W, H).withDestinationDir(OUT).disableCounterPrefix());
    }
}
