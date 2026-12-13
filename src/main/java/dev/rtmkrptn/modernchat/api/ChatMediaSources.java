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
         * True to show this media bare, as it is: its message gets no bubble or card behind it,
         * is never joined to the messages around it, and leaves out a name row the style would
         * put above it. For media with a shape of its own (a round video).
         */
        default boolean bare(URI uri) { return false; }

        /**
         * True to keep this media on screen while the chat no longer shows it (a video playing
         * with sound): under the closed chat, in the column open chat showed it in. Asked every
         * frame; Modern Chat moves it between the chat and there in one continuous movement, and
         * lets it leave as the chat style says once this is false.
         */
        default boolean keepOnScreen(URI uri) { return false; }

        /**
         * Its size in chat, in GUI units, when known before it loads (a round video is always the
         * same size), or null. The chat keeps that room for it while it loads, in its shape, so
         * nothing moves when it arrives.
         */
        default @Nullable Size size(URI uri) { return null; }

        /** The media's outline: a round video is a {@link dev.rtmkrptn.modernchat.element.Media.Shape#CIRCLE}. */
        default dev.rtmkrptn.modernchat.element.Media.Shape shape(URI uri) {
            return dev.rtmkrptn.modernchat.element.Media.Shape.RECT;
        }

        /**
         * What to show over the media now, asked every frame it is drawn: how far it has played,
         * whether it has sound. The chat style draws them in its own look, in chat and in the dock
         * alike; the mod's texture holds only the media's own pixels.
         */
        default java.util.List<dev.rtmkrptn.modernchat.element.Media.Overlay> overlays(URI uri) {
            return java.util.List.of();
        }

        /** Modern Chat no longer shows it (memory budget, chat cleared): free the texture. */
        default void release(URI uri) {}
    }

    /** A size in chat, in GUI units. */
    public record Size(int width, int height) {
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
