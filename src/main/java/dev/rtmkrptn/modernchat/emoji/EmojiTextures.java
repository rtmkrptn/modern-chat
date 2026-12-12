package dev.rtmkrptn.modernchat.emoji;

import com.mojang.blaze3d.platform.NativeImage;
import dev.rtmkrptn.modernchat.ModernChatClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;

import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Large emoji for the picker. The 72px Twemoji originals are resized to exactly the number of
 * screen pixels they cover (size x GUI scale), so they are drawn 1:1: sharp at any GUI scale.
 * Decoding and resizing run on a background thread; the render thread only uploads finished
 * images, a few dozen small ones per frame at most, so scrolling never waits on them.
 */
public final class EmojiTextures {
    private static final int MAX_CACHED = 600;
    private static final int UPLOADS_PER_FRAME = 48;

    private static final Map<String, Identifier> CACHE = new LinkedHashMap<>(256, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Identifier> eldest) {
            if (size() <= MAX_CACHED) return false;
            Minecraft.getInstance().getTextureManager().release(eldest.getValue());
            return true;
        }
    };
    private static final Set<String> MISSING = ConcurrentHashMap.newKeySet();
    private static final Set<String> PENDING = ConcurrentHashMap.newKeySet();
    private static final Queue<Ready> READY = new ConcurrentLinkedQueue<>();
    private static final ExecutorService WORKER = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "Modern Chat emoji loader");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        return t;
    });
    private static int counter;

    private record Ready(String key, int index, NativeImage image) {
    }

    private EmojiTextures() {
    }

    private static int pixels(int size) {
        return size * Math.max(1, Minecraft.getInstance().getWindow().getGuiScale());
    }

    /** Draws the emoji as a size x size (GUI pixels) square; false if its image isn't ready yet. */
    public static boolean draw(GuiGraphicsExtractor g, ColorEmoji.Entry e, int x, int y, int size) {
        int px = pixels(size);
        Identifier id = CACHE.get(e.index() + "@" + px);
        if (id == null) {
            request(e.index(), px);
            return false;
        }
        g.blit(dev.rtmkrptn.modernchat.compat.Mc.GUI_TEXTURED, id, x, y, 0f, 0f, size, size, px, px, px, px);
        return true;
    }

    /** Starts making the emoji's image if it isn't there yet (for rows about to scroll in). */
    public static void prefetch(ColorEmoji.Entry e, int size) {
        request(e.index(), pixels(size));
    }

    /** Uploads finished images. Call once per frame on the render thread, before drawing. */
    public static void uploadReady() {
        Minecraft mc = Minecraft.getInstance();
        for (int i = 0; i < UPLOADS_PER_FRAME; i++) {
            Ready r = READY.poll();
            if (r == null) return;
            Identifier id = Identifier.fromNamespaceAndPath("modernchat", "emoji_hd/" + r.index() + "_" + counter++);
            dev.rtmkrptn.modernchat.compat.Mc.registerImage(id, () -> "Modern Chat emoji " + r.index(), r.image());
            CACHE.put(r.key(), id);
            PENDING.remove(r.key());
        }
    }

    private static void request(int index, int px) {
        String key = index + "@" + px;
        if (CACHE.containsKey(key) || MISSING.contains(key) || !PENDING.add(key)) return;
        WORKER.execute(() -> {
            NativeImage image = load(index, px);
            if (image == null) {
                MISSING.add(key);
                PENDING.remove(key);
            } else {
                READY.add(new Ready(key, index, image));
            }
        });
    }

    private static NativeImage load(int index, int px) {
        Identifier file = Identifier.fromNamespaceAndPath("modernchat", "textures/emoji_hd/" + index + ".png");
        Optional<Resource> res = Minecraft.getInstance().getResourceManager().getResource(file);
        if (res.isEmpty()) return null;
        try (InputStream in = res.get().open(); NativeImage src = NativeImage.read(in)) {
            int sw = src.getWidth();
            int sh = src.getHeight();
            int[] argb = new int[sw * sh];
            for (int y = 0; y < sh; y++) {
                for (int x = 0; x < sw; x++) argb[y * sw + x] = src.getPixel(x, y);
            }
            int[] out = resize(argb, sw, sh, px, px);
            NativeImage image = new NativeImage(px, px, true);
            for (int y = 0; y < px; y++) {
                for (int x = 0; x < px; x++) image.setPixel(x, y, out[y * px + x]);
            }
            return image;
        } catch (Exception ex) {
            ModernChatClient.LOGGER.debug("Couldn't load emoji image {}", file, ex);
            return null;
        }
    }

    /**
     * Separable resize with premultiplied alpha (no dark fringes): area-averaging when shrinking,
     * linear when growing. ARGB in, ARGB out.
     */
    static int[] resize(int[] src, int sw, int sh, int dw, int dh) {
        float[][] ch = new float[4][sw * sh];
        for (int i = 0; i < src.length; i++) {
            int c = src[i];
            float a = (c >>> 24) / 255f;
            ch[0][i] = a;
            ch[1][i] = ((c >> 16) & 0xFF) * a;
            ch[2][i] = ((c >> 8) & 0xFF) * a;
            ch[3][i] = (c & 0xFF) * a;
        }
        float[][] mid = new float[4][dw * sh];
        for (int k = 0; k < 4; k++) {
            for (int y = 0; y < sh; y++) resample1d(ch[k], y * sw, 1, sw, mid[k], y * dw, 1, dw);
        }
        float[][] fin = new float[4][dw * dh];
        for (int k = 0; k < 4; k++) {
            for (int x = 0; x < dw; x++) resample1d(mid[k], x, dw, sh, fin[k], x, dw, dh);
        }
        int[] out = new int[dw * dh];
        for (int i = 0; i < out.length; i++) {
            float a = fin[0][i];
            if (a <= 0.002f) continue;
            out[i] = (Math.min(255, Math.round(a * 255)) << 24)
                    | (Math.min(255, Math.round(fin[1][i] / a)) << 16)
                    | (Math.min(255, Math.round(fin[2][i] / a)) << 8)
                    | Math.min(255, Math.round(fin[3][i] / a));
        }
        return out;
    }

    private static void resample1d(float[] in, int inOff, int inStride, int n, float[] out, int outOff, int outStride, int m) {
        float scale = n / (float) m;
        if (scale >= 1f) {
            // Shrinking: each output sample is the average of the input span it covers.
            for (int j = 0; j < m; j++) {
                float a = j * scale;
                float b = a + scale;
                float sum = 0;
                for (int i = (int) a; i < Math.min(n, (int) Math.ceil(b)); i++) {
                    float cover = Math.min(b, i + 1) - Math.max(a, i);
                    if (cover > 0) sum += in[inOff + i * inStride] * cover;
                }
                out[outOff + j * outStride] = sum / scale;
            }
        } else {
            for (int j = 0; j < m; j++) {
                float f = (j + 0.5f) * scale - 0.5f;
                int i0 = (int) Math.floor(f);
                float t = f - i0;
                int a = Math.clamp(i0, 0, n - 1);
                int b = Math.clamp(i0 + 1, 0, n - 1);
                out[outOff + j * outStride] = in[inOff + a * inStride] * (1 - t) + in[inOff + b * inStride] * t;
            }
        }
    }
}
