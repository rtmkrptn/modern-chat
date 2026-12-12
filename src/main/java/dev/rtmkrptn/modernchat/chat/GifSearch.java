package dev.rtmkrptn.modernchat.chat;


import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.rtmkrptn.modernchat.ModernChatClient;
import dev.rtmkrptn.modernchat.config.ModernChatConfig;
import dev.rtmkrptn.modernchat.media.MediaRef;
import dev.rtmkrptn.modernchat.media.MediaRegistry;
import net.minecraft.client.Minecraft;
import org.jspecify.annotations.Nullable;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * GIF search for the picker, from GIPHY (Tenor's public API closed on 30 June 2026). Trending
 * GIFs when the query is empty; typing waits a moment before searching. Previews are small GIFs
 * loaded through Modern Chat's own image loader. Needs the user's own free GIPHY API key.
 */
public final class GifSearch {
    private static final String API = "https://api.giphy.com/v1/gifs/";
    private static final int PAGE = 24;
    private static final long DEBOUNCE_MS = 350;
    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(8))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    /** One result: a small preview to show and the link that gets sent. */
    public record Gif(String id, String title, MediaRef preview, int width, int height, String shareUrl) {
    }

    private final List<Gif> results = new ArrayList<>();
    private String query = "";
    private @Nullable String pending = "";
    private long pendingAt;
    private int generation;
    private boolean loading;
    private boolean exhausted;
    private @Nullable String error;

    public static boolean hasKey() {
        return !ModernChatConfig.get().giphyApiKey.isBlank();
    }

    public List<Gif> results() {
        return results;
    }

    public boolean loading() {
        return loading;
    }

    public @Nullable String error() {
        return error;
    }

    public String query() {
        return query;
    }

    /** Typing: searches once the query has been still for a moment. */
    public void setQuery(String q) {
        pending = q.trim();
        pendingAt = System.currentTimeMillis();
    }

    /** Call every frame. */
    public void tick() {
        if (pending != null && System.currentTimeMillis() - pendingAt >= (results.isEmpty() && pending.isEmpty() ? 0 : DEBOUNCE_MS)) {
            String q = pending;
            pending = null;
            if (!q.equals(query) || (results.isEmpty() && !loading)) start(q);
        }
    }

    public void retry() {
        start(query);
    }

    private void start(String q) {
        query = q;
        results.clear();
        exhausted = false;
        error = null;
        generation++;
        fetch(0);
    }

    /** More results when the user scrolls near the end. */
    public void loadMore() {
        if (!loading && !exhausted && error == null && !results.isEmpty()) fetch(results.size());
    }

    private void fetch(int offset) {
        if (!hasKey()) return;
        loading = true;
        int gen = generation;
        String key = URLEncoder.encode(ModernChatConfig.get().giphyApiKey.trim(), StandardCharsets.UTF_8);
        String url = query.isEmpty()
                ? API + "trending?api_key=" + key + "&limit=" + PAGE + "&offset=" + offset + "&rating=pg-13"
                : API + "search?api_key=" + key + "&q=" + URLEncoder.encode(query, StandardCharsets.UTF_8)
                + "&limit=" + PAGE + "&offset=" + offset + "&rating=pg-13&lang=en";
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(10))
                .header("Accept", "application/json")
                .header("User-Agent", "ChatMessages (Minecraft mod)")
                .build();
        Minecraft mc = Minecraft.getInstance();
        CLIENT.sendAsync(request, HttpResponse.BodyHandlers.ofString()).whenComplete((response, failure) -> mc.execute(() -> {
            if (gen != generation) return;
            loading = false;
            if (failure != null) {
                error = dev.rtmkrptn.modernchat.Lang.t("gif.unreachable");
                ModernChatClient.LOGGER.debug("GIPHY request failed", failure);
                return;
            }
            if (response.statusCode() == 401 || response.statusCode() == 403) {
                error = dev.rtmkrptn.modernchat.Lang.t("gif.bad_key");
                return;
            }
            if (response.statusCode() == 429) {
                error = dev.rtmkrptn.modernchat.Lang.t("gif.rate_limit");
                return;
            }
            if (response.statusCode() != 200) {
                error = dev.rtmkrptn.modernchat.Lang.t("gif.error", response.statusCode());
                return;
            }
            try {
                List<Gif> page = parse(response.body());
                if (page.size() < PAGE) exhausted = true;
                results.addAll(page);
            } catch (RuntimeException e) {
                error = dev.rtmkrptn.modernchat.Lang.t("gif.unexpected");
                ModernChatClient.LOGGER.debug("Bad GIPHY reply", e);
            }
        }));
    }

    public static List<Gif> parse(String body) {
        List<Gif> out = new ArrayList<>();
        JsonArray data = JsonParser.parseString(body).getAsJsonObject().getAsJsonArray("data");
        for (JsonElement el : data) {
            JsonObject gif = el.getAsJsonObject();
            String id = gif.get("id").getAsString();
            JsonObject images = gif.getAsJsonObject("images");
            JsonObject small = images.has("fixed_width_small") ? images.getAsJsonObject("fixed_width_small")
                    : images.getAsJsonObject("fixed_width");
            if (small == null || !small.has("url")) continue;
            int w = intOf(small, "width");
            int h = intOf(small, "height");
            if (w <= 0 || h <= 0) continue;
            MediaRef preview = MediaRegistry.register(URI.create(small.get("url").getAsString()));
            String title = gif.has("title") ? gif.get("title").getAsString() : "";
            out.add(new Gif(id, title, preview, w, h, shareUrl(id, images)));
        }
        return out;
    }

    /**
     * A short, stable link to send: GIPHY's "downsized" copy (kept under 2 MB) without the
     * tracking query, e.g. https://media.giphy.com/media/ID/giphy-downsized.gif.
     */
    static String shareUrl(String id, JsonObject images) {
        String file = "giphy.gif";
        if (images.has("downsized")) {
            JsonObject d = images.getAsJsonObject("downsized");
            if (d.has("url")) {
                String path = URI.create(d.get("url").getAsString()).getPath();
                String name = path.substring(path.lastIndexOf('/') + 1);
                if (name.endsWith(".gif")) file = name;
            }
        }
        return "https://media.giphy.com/media/" + id + "/" + file;
    }

    private static int intOf(JsonObject o, String key) {
        try {
            return o.has(key) ? Integer.parseInt(o.get(key).getAsString()) : 0;
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
