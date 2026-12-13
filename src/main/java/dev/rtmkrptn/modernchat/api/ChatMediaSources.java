package dev.rtmkrptn.modernchat.api;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

import java.net.URI;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Lets another mod show its own media in chat the way Modern Chat shows pictures. The mod
 * registers a link scheme; a chat message whose text carries a click event that opens such a
 * link ({@code ClickEvent.OpenUrl}) gets the media laid out in place of the link, grouped,
 * faded and clipped like a picture. The mod owns the texture and may change its pixels every
 * frame (video). Everything here is called on the render thread.
 */
public final class ChatMediaSources {
    private static final Map<String, Source> SOURCES = new ConcurrentHashMap<>();

    private ChatMediaSources() {}

    /** Handles links of {@code scheme} (e.g. "beyond" for beyond://...). Call during client init. */
    public static void register(String scheme, Source source) {
        SOURCES.put(scheme.toLowerCase(Locale.ROOT), source);
    }

    public static @Nullable Source get(@Nullable URI uri) {
        if (uri == null || uri.getScheme() == null) return null;
        return SOURCES.get(uri.getScheme().toLowerCase(Locale.ROOT));
    }

    public static boolean handles(@Nullable URI uri) {
        return get(uri) != null;
    }

    public interface Source {
        /** Starts loading; call {@link Loading#ready} or {@link Loading#failed} later, on the render thread. */
        void load(URI uri, Loading loading);

        /** Called each frame the media is drawn, before it is drawn: update the texture here. */
        default void onDrawn(URI uri) {}

        /** The media was clicked in chat. Links of a registered scheme never open a browser. */
        default void onClick(URI uri) {}

        /** Tooltip while the media is hovered, or null for none. */
        default @Nullable Component hover(URI uri) { return null; }

        /**
         * True while the mod shows this media somewhere else itself (pinned under the chat, say):
         * chat then keeps its place empty instead of drawing it twice.
         */
        default boolean shownElsewhere(URI uri) { return false; }

        /** Modern Chat no longer shows it (memory budget, chat cleared): free the texture. */
        default void release(URI uri) {}
    }

    public interface Loading {
        /**
         * @param texture       the texture to draw, already registered with the texture manager
         * @param textureWidth  its size in pixels
         * @param displayWidth  size in chat, in GUI units
         */
        void ready(Identifier texture, int textureWidth, int textureHeight, int displayWidth, int displayHeight);

        void failed(String reason);
    }
}
