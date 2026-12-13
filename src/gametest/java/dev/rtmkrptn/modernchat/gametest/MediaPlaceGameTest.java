package dev.rtmkrptn.modernchat.gametest;

import dev.rtmkrptn.modernchat.api.ChatMediaSources;
import dev.rtmkrptn.modernchat.compat.Mc;
import dev.rtmkrptn.modernchat.element.Media;
import dev.rtmkrptn.modernchat.media.MediaDecoder;
import dev.rtmkrptn.modernchat.media.MediaFetcher;
import dev.rtmkrptn.modernchat.media.MediaRef;
import dev.rtmkrptn.modernchat.media.MediaRegistry;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.net.URI;

/**
 * Media that is still loading holds the place it will have: its size, as soon as anything says
 * it, and its shape. Runs with the rest; {@code MODERNCHAT_TEST=media ./gradlew runClientGameTest}
 * runs it alone.
 */
public class MediaPlaceGameTest implements FabricClientGameTest {
    private int failures;

    @Override
    public void runTest(ClientGameTestContext ctx) {
        if (System.getenv("MODERNCHAT_SHOTS") != null) return;
        String only = System.getenv("MODERNCHAT_TEST");
        if (only != null && !only.equals("media")) return;

        step("a picture's first bytes say the size it will have in chat");
        int[][] sizes = {{517, 233}, {40, 30}, {90, 400}};
        for (int[] size : sizes) {
            for (String format : new String[] {"png", "gif", "jpeg", "bmp"}) {
                byte[] bytes = picture(format, size[0], size[1]);
                if (format.equals("jpeg")) bytes = withBigExif(bytes);
                String name = format + " " + size[0] + "x" + size[1];
                int[] early = MediaFetcher.pixelSize(java.util.Arrays.copyOf(bytes, Math.min(bytes.length, 64 * 1024)));
                check(name + ": size read from its first bytes", size[0] + "x" + size[1], early == null ? "none" : early[0] + "x" + early[1]);
                if (early == null) continue;
                String held = ctx.computeOnClient(mc -> {
                    MediaDecoder.InChat inChat = MediaDecoder.inChat(early[0], early[1]);
                    return inChat.width() + "x" + inChat.height();
                });
                byte[] all = bytes;
                String loaded = ctx.computeOnClient(mc -> {
                    try {
                        MediaDecoder.Decoded d = MediaDecoder.decode(all, java.util.Objects.requireNonNull(MediaFetcher.sniff(all)));
                        return d.displayWidth() + "x" + d.displayHeight();
                    } catch (java.io.IOException e) {
                        return e.toString();
                    }
                });
                check(name + ": the place held while loading is the size it gets", loaded, held);
            }
        }

        try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
            ctx.waitFor(mc -> mc.player != null && mc.level != null);
            ctx.waitTicks(20);

            step("another mod's media that says its size holds it, in its shape, while it loads");
            ctx.runOnClient(mc -> {
                ChatMediaSources.register("testround", new Waiting(Media.Shape.CIRCLE, new ChatMediaSources.Size(80, 80)));
                ChatMediaSources.register("testwide", new Waiting(Media.Shape.RECT, new ChatMediaSources.Size(120, 50)));
                for (String link : new String[] {"testround://a", "testwide://b"}) {
                    Mc.chat().addClientSystemMessage(Component.literal(link).withStyle(s -> s.withClickEvent(new ClickEvent.OpenUrl(URI.create(link)))));
                }
            });
            ctx.setScreen(() -> new ChatScreen("", false));
            ctx.waitForScreen(ChatScreen.class);
            ctx.waitTicks(10);
            check("a round video holds its round place", "LOADING 80x80", ctx.computeOnClient(mc -> describe("testround://a")));
            check("a wide one holds its own", "LOADING 120x50", ctx.computeOnClient(mc -> describe("testwide://b")));
            ctx.takeScreenshot("media-loading-places");

            step("the chat's lines never change under it while it draws");
            // The path of a crash seen in play: media dropped from memory comes back on screen, and
            // loading it again (here at another size) asks for the chat's lines to be rebuilt
            // from inside the chat's own drawing.
            Shrinking shrinking = new Shrinking();
            ctx.runOnClient(mc -> {
                ChatMediaSources.register("testshrink", shrinking);
                // On screen, the oldest message: the lines it walks after it are the ones a rebuild takes away.
                Mc.chat().clearMessages(false);
                String link = "testshrink://c";
                Mc.chat().addClientSystemMessage(Component.literal(link).withStyle(s -> s.withClickEvent(new ClickEvent.OpenUrl(URI.create(link)))));
                for (int i = 0; i < 3; i++) Mc.chat().addClientSystemMessage(Component.literal("after " + i));
            });
            ctx.waitTicks(5);
            for (int round = 0; round < 8; round++) {
                ctx.runOnClient(mc -> evict(MediaRegistry.register(URI.create("testshrink://c"))));
                ctx.waitTicks(2);
            }
            check("it came back each time, at its new size, and nothing broke", "true", String.valueOf(shrinking.loads >= 8));
            ctx.setScreen(() -> null);
        }
        System.out.println("[Media place gametest] " + (failures == 0 ? "ALL CHECKS PASSED" : failures + " CHECK(S) FAILED"));
        if (failures > 0) throw new AssertionError(failures + " media place check(s) failed; see log");
    }

    private static String describe(String link) {
        MediaRef ref = MediaRegistry.register(URI.create(link));
        return ref.state() + " " + ref.displayWidth() + "x" + ref.displayHeight();
    }

    /** A mod's media that loads at once, each time at the other of two sizes. */
    private static final class Shrinking implements ChatMediaSources.Source {
        int loads;

        @Override
        public void load(URI uri, ChatMediaSources.Loading loading) {
            int side = loads++ % 2 == 0 ? 96 : 24;
            loading.ready(net.minecraft.resources.Identifier.withDefaultNamespace("textures/block/stone.png"), 16, 16, side, side);
        }
    }

    /** As the memory budget does: the texture is dropped, and loads again once it shows. */
    private static void evict(MediaRef ref) {
        try {
            java.lang.reflect.Field state = MediaRef.class.getDeclaredField("state");
            state.setAccessible(true);
            state.set(ref, MediaRef.State.EVICTED);
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
    }

    /** A mod's media that never finishes loading. */
    private record Waiting(Media.Shape shape, ChatMediaSources.Size size) implements ChatMediaSources.Source {
        @Override
        public void load(URI uri, ChatMediaSources.Loading loading) {
        }

        @Override
        public ChatMediaSources.Size size(URI uri) {
            return size;
        }

        @Override
        public Media.Shape shape(URI uri) {
            return shape;
        }
    }

    private static byte[] picture(String format, int w, int h) {
        BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) image.setRGB(x, y, (x * 7 ^ y * 13) & 0xFFFFFF);
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            if (!ImageIO.write(image, format, out)) throw new IllegalStateException("no writer for " + format);
            return out.toByteArray();
        } catch (java.io.IOException e) {
            throw new RuntimeException(e);
        }
    }

    /** A camera's JPEG: a large EXIF block before the frame header that holds the size. */
    private static byte[] withBigExif(byte[] jpeg) {
        int exif = 30_000;
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(jpeg, 0, 2); // start of image
        out.write(0xFF);
        out.write(0xE1); // APP1
        out.write((exif + 2) >> 8);
        out.write((exif + 2) & 0xFF);
        out.write(new byte[exif], 0, exif);
        out.write(jpeg, 2, jpeg.length - 2);
        return out.toByteArray();
    }

    private void check(String name, String want, String got) {
        boolean ok = want.equals(got);
        if (!ok) failures++;
        System.out.println("[Media place gametest] " + (ok ? "ok   " : "FAIL ") + name + (ok ? "" : " — want <" + want + "> got <" + got + ">"));
    }

    private static void step(String name) {
        System.out.println("[Media place gametest] == " + name);
    }
}
