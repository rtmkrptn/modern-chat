package dev.rtmkrptn.modernchat.media;

import com.mojang.blaze3d.platform.NativeImage;
import dev.rtmkrptn.modernchat.ModernChatClient;
import dev.rtmkrptn.modernchat.config.ModernChatConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

import java.net.URI;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Owns every {@link MediaRef}: hands out ids, runs fetch + decode on worker threads, uploads
 * textures on the render thread, and keeps total texture memory under the configured budget by
 * evicting the least recently drawn media.
 *
 * <p>Render-thread only, apart from the worker tasks it starts.
 */
public final class MediaRegistry {
    /** Conservative atlas limit; every GPU Minecraft supports handles 4096. */
    static final int MAX_TEXTURE_SIZE = 4096;
    private static final int MAX_REFS = 512;

    private static final Map<Integer, MediaRef> BY_ID = new HashMap<>();
    private static final Map<String, MediaRef> BY_URL = new HashMap<>();
    private static final AtomicInteger NEXT_ID = new AtomicInteger(1);
    private static final AtomicInteger WORKER_ID = new AtomicInteger(1);
    private static final ExecutorService WORKERS = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "Modern Chat media " + WORKER_ID.getAndIncrement());
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        return t;
    });

    private MediaRegistry() {
    }

    public static MediaRef register(URI uri) {
        String key = uri.toString();
        MediaRef ref = BY_URL.get(key);
        if (ref != null) return ref;
        if (BY_ID.size() >= MAX_REFS) pruneIdle();
        ref = new MediaRef(NEXT_ID.getAndIncrement(), uri, MediaLinks.looksLikeImage(uri));
        BY_ID.put(ref.id, ref);
        BY_URL.put(key, ref);
        return ref;
    }

    /** The media for {@code uri} if chat has seen it, without registering it. */
    public static @Nullable MediaRef find(URI uri) {
        return BY_URL.get(uri.toString());
    }

    public static @Nullable MediaRef get(int id) {
        return BY_ID.get(id);
    }

    /** Called when the user clicks a media link: load it, or toggle it once loaded. */
    public static void onClicked(MediaRef ref) {
        switch (ref.state) {
            case IDLE, FAILED -> {
                ref.userRequested = true;
                requestLoad(ref);
            }
            case LOADING -> { }
            case READY, EVICTED -> {
                ref.hidden = !ref.hidden;
                if (!ref.hidden && ref.state == MediaRef.State.EVICTED) requestLoad(ref);
                ModernChatClient.refreshChatLayout();
            }
        }
    }

    public static void requestLoad(MediaRef ref) {
        if (ref.state == MediaRef.State.LOADING || ref.state == MediaRef.State.READY) return;
        if (ref.external != null) {
            loadExternal(ref);
            return;
        }
        if (!MediaFetcher.isLoadableScheme(ref.uri)) {
            fail(ref, dev.rtmkrptn.modernchat.Lang.t("media.https_only"));
            return;
        }
        ref.state = MediaRef.State.LOADING;
        if (ref.likelyImage) ModernChatClient.refreshChatLayout(); // hide the link text right away
        ref.error = null;
        Minecraft mc = Minecraft.getInstance();
        WORKERS.execute(() -> {
            try {
                // The picture's size is in its first bytes: its place takes that size long
                // before the rest has arrived.
                MediaFetcher.Fetched fetched = MediaFetcher.fetch(ref.uri, (w, h) -> mc.execute(() -> {
                    if (BY_ID.get(ref.id) != ref || ref.state != MediaRef.State.LOADING) return;
                    MediaDecoder.InChat size = MediaDecoder.inChat(w, h);
                    holdPlace(ref, size.width(), size.height());
                }));
                MediaDecoder.Decoded decoded = fetched.bytes() == null ? null : MediaDecoder.decode(fetched.bytes(), fetched.format());
                mc.execute(() -> {
                    if (decoded == null) uploadTextOnly(ref, fetched.page());
                    else upload(ref, decoded, fetched.fromPage(), fetched.page());
                });
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                mc.execute(() -> fail(ref, dev.rtmkrptn.modernchat.Lang.t("media.interrupted")));
            } catch (Exception e) {
                String reason = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
                ModernChatClient.LOGGER.debug("Media load failed for {}", ref.uri, e);
                mc.execute(() -> fail(ref, reason));
            } catch (OutOfMemoryError e) {
                mc.execute(() -> fail(ref, dev.rtmkrptn.modernchat.Lang.t("media.too_large_decode")));
            }
        });
    }

    /** Media another mod draws: it registers the texture, this lays it out like a picture. */
    private static void loadExternal(MediaRef ref) {
        ref.state = MediaRef.State.LOADING;
        ref.error = null;
        var size = ref.external.size(ref.uri);
        if (size != null) {
            ref.displayWidth = size.width();
            ref.displayHeight = size.height();
        }
        ModernChatClient.refreshChatLayout();
        ref.external.load(ref.uri, new dev.rtmkrptn.modernchat.api.ChatMediaSources.Loading() {
            @Override
            public void ready(Identifier texture, int textureWidth, int textureHeight, int displayWidth, int displayHeight) {
                if (BY_ID.get(ref.id) != ref || ref.state != MediaRef.State.LOADING) return;
                boolean layoutChanged = ref.displayWidth != displayWidth || ref.displayHeight != displayHeight;
                ref.texture = texture;
                ref.scale = 1;
                ref.frameWidth = textureWidth;
                ref.frameHeight = textureHeight;
                ref.frameCount = 1;
                ref.columns = 1;
                ref.textureWidth = textureWidth;
                ref.textureHeight = textureHeight;
                ref.frameEnds = new int[] {0};
                ref.bytes = (long) textureWidth * textureHeight * 4;
                ref.displayWidth = displayWidth;
                ref.displayHeight = displayHeight;
                ref.lastDrawnMs = System.currentTimeMillis();
                ref.fromPage = false;
                ref.page = null;
                ref.state = MediaRef.State.READY;
                enforceBudget(ref);
                if (layoutChanged) ModernChatClient.refreshChatLayout();
            }

            @Override
            public void failed(String reason) {
                if (BY_ID.get(ref.id) != ref) return;
                fail(ref, reason);
            }
        });
    }

    /** Loading media takes the size it will have, so nothing moves when it arrives. */
    private static void holdPlace(MediaRef ref, int width, int height) {
        if (ref.displayWidth == width && ref.displayHeight == height) return;
        ref.displayWidth = width;
        ref.displayHeight = height;
        ModernChatClient.refreshChatLayout();
    }

    private static void fail(MediaRef ref, String reason) {
        boolean layoutChanged = ref.displayHeight > 0 || ref.likelyImage;
        ref.state = MediaRef.State.FAILED;
        ref.error = reason;
        // Most links in chat aren't pictures; only say something when the user asked for this one.
        if (ref.userRequested) {
            ModernChatClient.notify(dev.rtmkrptn.modernchat.Lang.c("media.failed", ref.uri.getHost(), reason)
                    .withStyle(ChatFormatting.GRAY));
        }
        ref.displayHeight = 0;
        if (layoutChanged) ModernChatClient.refreshChatLayout();
    }

    /** A web page that names no picture: its card is text only. */
    private static void uploadTextOnly(MediaRef ref, MediaFetcher.@Nullable PageInfo page) {
        if (BY_ID.get(ref.id) != ref) return;
        releaseTexture(ref);
        ref.displayWidth = 0;
        ref.displayHeight = 0;
        ref.fromPage = true;
        ref.page = page;
        ref.state = MediaRef.State.READY;
        ModernChatClient.refreshChatLayout();
    }

    private static void upload(MediaRef ref, MediaDecoder.Decoded decoded, boolean fromPage, MediaFetcher.@Nullable PageInfo page) {
        if (BY_ID.get(ref.id) != ref) return; // cleared while loading

        int fw = decoded.frameWidth();
        int fh = decoded.frameHeight();
        int count = decoded.frames().size();
        int columns = Math.max(1, Math.min(count, MAX_TEXTURE_SIZE / fw));
        int maxRows = Math.max(1, MAX_TEXTURE_SIZE / fh);
        count = Math.min(count, columns * maxRows);
        int rows = (count + columns - 1) / columns;
        int texW = columns * fw;
        int texH = rows * fh;

        NativeImage atlas = new NativeImage(texW, texH, true);
        for (int i = 0; i < count; i++) {
            int[] frame = decoded.frames().get(i);
            int ox = (i % columns) * fw;
            int oy = (i / columns) * fh;
            for (int y = 0; y < fh; y++) {
                for (int x = 0; x < fw; x++) {
                    atlas.setPixel(ox + x, oy + y, frame[y * fw + x]); // setPixel takes ARGB
                }
            }
        }

        Identifier id = Identifier.fromNamespaceAndPath(ModernChatClient.MOD_ID, "media/" + ref.id);
        dev.rtmkrptn.modernchat.compat.Mc.registerImage(id, () -> "Modern Chat " + ref.uri.getHost(), atlas);

        int[] ends = new int[count];
        int t = 0;
        for (int i = 0; i < count; i++) {
            t += decoded.delaysMs()[i];
            ends[i] = t;
        }

        boolean layoutChanged = ref.displayWidth != decoded.displayWidth() || ref.displayHeight != decoded.displayHeight()
                || ref.fromPage != fromPage || !java.util.Objects.equals(ref.page, page);
        ref.texture = id;
        ref.scale = decoded.scale();
        ref.frameWidth = fw;
        ref.frameHeight = fh;
        ref.frameCount = count;
        ref.columns = columns;
        ref.textureWidth = texW;
        ref.textureHeight = texH;
        ref.frameEnds = ends;
        ref.bytes = (long) texW * texH * 4;
        ref.displayWidth = decoded.displayWidth();
        ref.displayHeight = decoded.displayHeight();
        ref.animationStartMs = System.currentTimeMillis();
        ref.lastDrawnMs = ref.animationStartMs;
        ref.fromPage = fromPage;
        ref.page = page;
        ref.state = MediaRef.State.READY;

        enforceBudget(ref);
        // A reload after eviction keeps the same size, so the chat needs no re-layout.
        if (layoutChanged) ModernChatClient.refreshChatLayout();
    }

    /** Evicts least-recently-drawn textures until the total fits the budget. */
    private static void enforceBudget(MediaRef keep) {
        long budget = ModernChatConfig.get().textureMemoryBudgetMb * 1024L * 1024L;
        long total = 0;
        for (MediaRef r : BY_ID.values()) if (r.state == MediaRef.State.READY) total += r.bytes;
        while (total > budget) {
            MediaRef oldest = null;
            for (MediaRef r : BY_ID.values()) {
                if (r == keep || r.state != MediaRef.State.READY) continue;
                if (oldest == null || r.lastDrawnMs < oldest.lastDrawnMs) oldest = r;
            }
            if (oldest == null) break;
            total -= oldest.bytes;
            evict(oldest);
        }
    }

    /** Frees the texture but keeps the size, so the chat layout does not move. */
    private static void evict(MediaRef ref) {
        releaseTexture(ref);
        ref.state = MediaRef.State.EVICTED;
    }

    private static void releaseTexture(MediaRef ref) {
        if (ref.texture != null) {
            if (ref.external != null) ref.external.release(ref.uri); // its texture, its to free
            else Minecraft.getInstance().getTextureManager().release(ref.texture);
            ref.texture = null;
        }
        ref.bytes = 0;
    }

    /** Drops refs that never loaded, oldest first, to bound memory in very long sessions. */
    private static void pruneIdle() {
        List<MediaRef> idle = new ArrayList<>();
        for (MediaRef r : BY_ID.values()) {
            if (r.state == MediaRef.State.IDLE || r.state == MediaRef.State.FAILED) idle.add(r);
        }
        idle.sort((a, b) -> Integer.compare(a.id, b.id));
        for (int i = 0; i < idle.size() / 2 + 1 && i < idle.size(); i++) {
            MediaRef r = idle.get(i);
            BY_ID.remove(r.id);
            BY_URL.remove(r.uri.toString());
        }
    }

    /**
     * Loads every picture on screen again, for a new quality setting. Each keeps showing until
     * its new texture is ready, so the chat does not jump.
     */
    public static void reloadAll() {
        Minecraft mc = Minecraft.getInstance();
        for (MediaRef ref : List.copyOf(BY_ID.values())) {
            if (ref.state != MediaRef.State.READY || ref.external != null) continue;
            WORKERS.execute(() -> {
                try {
                    MediaFetcher.Fetched fetched = MediaFetcher.fetch(ref.uri);
                    if (fetched.bytes() == null) return;
                    MediaDecoder.Decoded decoded = MediaDecoder.decode(fetched.bytes(), fetched.format());
                    mc.execute(() -> {
                        if (ref.state == MediaRef.State.READY) upload(ref, decoded, fetched.fromPage(), fetched.page());
                    });
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (Exception | OutOfMemoryError e) {
                    ModernChatClient.LOGGER.debug("Media reload failed for {}", ref.uri, e);
                }
            });
        }
    }

    /** Releases every texture; links already in chat can be clicked to load again. */
    public static void clear() {
        for (MediaRef r : BY_ID.values()) {
            releaseTexture(r);
            r.state = MediaRef.State.IDLE;
            r.displayWidth = 0;
            r.displayHeight = 0;
            r.hidden = false;
        }
        ModernChatClient.refreshChatLayout();
    }

    public static long textureBytes() {
        long total = 0;
        for (MediaRef r : BY_ID.values()) if (r.state == MediaRef.State.READY) total += r.bytes;
        return total;
    }
}
