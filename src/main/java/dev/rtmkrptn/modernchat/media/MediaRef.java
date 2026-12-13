package dev.rtmkrptn.modernchat.media;

import dev.rtmkrptn.modernchat.render.ChatRenderState;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

import java.net.URI;

/**
 * One media URL seen in chat, plus everything needed to draw it once loaded.
 * Mutated on the render thread only; the worker thread hands results back via
 * {@code Minecraft.execute}.
 */
public final class MediaRef {
    public enum State { IDLE, LOADING, READY, FAILED, EVICTED }

    public final int id;
    public final URI uri;

    State state = State.IDLE;
    @Nullable String error;
    /** Collapsed by the user clicking the link again. */
    boolean hidden;
    /** The user clicked to load this, so a failure is worth telling them about. */
    boolean userRequested;
    /** The picture is a web page's preview, not the link itself; the link text stays visible. */
    boolean fromPage;
    /** A web page's preview text, when the link is a page. */
    MediaFetcher.@Nullable PageInfo page;
    /** The URL looks like a picture, so its text is hidden while it loads. */
    final boolean likelyImage;
    /** Another mod draws this (a registered link scheme); null for pictures from the web. */
    final dev.rtmkrptn.modernchat.api.ChatMediaSources.@Nullable Source external;

    // Layout; known once decoded and kept after eviction so the chat does not jump.
    int displayWidth;
    int displayHeight;

    // Texture atlas; valid while READY.
    @Nullable Identifier texture;
    int scale = 1;
    int frameWidth;
    int frameHeight;
    int frameCount;
    int columns;
    int textureWidth;
    int textureHeight;
    /** End time of each frame within one loop, in ms. */
    int[] frameEnds = new int[0];
    long bytes;

    /** Screen x (GUI units) of its left edge the last time open chat drew it; NaN if never. */
    float shownX = Float.NaN;
    /** The chat message last seen holding this media. Weak: chat may drop it. */
    private java.lang.ref.WeakReference<net.minecraft.client.multiplayer.chat.GuiMessage> message;

    long animationStartMs;
    long lastDrawnMs;
    long animationDecisionFrame = -1;
    boolean animatingThisFrame;

    MediaRef(int id, URI uri, boolean likelyImage) {
        this.id = id;
        this.uri = uri;
        this.external = dev.rtmkrptn.modernchat.api.ChatMediaSources.get(uri);
        this.likelyImage = likelyImage || external != null;
    }

    /** Whether another mod draws this media through a registered link scheme. */
    public boolean external() {
        return external != null;
    }

    /** Remembers where open chat draws it now: {@code x}, {@code y} under the current pose. */
    public void noteShownAt(net.minecraft.client.gui.GuiGraphicsExtractor g, int x, int y) {
        shownX = g.pose().transformPosition(x, y, new org.joml.Vector2f()).x;
    }

    /** Screen x (GUI units) of its left edge the last time open chat drew it, or NaN. */
    /** Notes the chat message this media was just drawn in. */
    public void noteMessage(net.minecraft.client.multiplayer.chat.GuiMessage holder) {
        if (message == null || message.get() != holder) message = new java.lang.ref.WeakReference<>(holder);
    }

    /** The chat message last seen holding this media, if chat still has it. */
    public net.minecraft.client.multiplayer.chat.@Nullable GuiMessage message() {
        return message == null ? null : message.get();
    }

    public float shownX() {
        return shownX;
    }

    /** Whether the link itself looks like a picture (by its address), rather than a page. */
    public boolean likelyImage() {
        return likelyImage;
    }

    public MediaFetcher.@Nullable PageInfo page() {
        return page;
    }

    /**
     * Whether this is a web page (shown as a link preview card) rather than a picture. Known
     * once loaded; until then, guessed from the address.
     */
    public boolean isPage() {
        return state == State.READY || state == State.EVICTED ? fromPage : !likelyImage;
    }

    /** Whether there is a card or picture to show: loaded, with a picture or page text. */
    public boolean hasContent() {
        return (state == State.READY || state == State.EVICTED) && (displayHeight > 0 || page != null);
    }

    public boolean fromPage() {
        return fromPage;
    }

    /**
     * Whether the link text should be left out of the chat line because the picture stands in
     * for it, and so does a web page's preview card once it has loaded (until then the link
     * stays, as the page may have no preview). Failed loads show it again.
     */
    public boolean replacesLinkText() {
        if (hidden) return false;
        return switch (state) {
            case READY, EVICTED -> fromPage ? hasContent() : displayHeight > 0;
            case LOADING -> likelyImage;
            default -> false;
        };
    }

    public State state() {
        return state;
    }

    public @Nullable String error() {
        return error;
    }

    public boolean hidden() {
        return hidden;
    }

    /** Whether the chat should reserve room for this media. */
    public boolean occupiesSpace() {
        return !hidden && hasContent();
    }

    public int displayWidth() {
        return displayWidth;
    }

    public int displayHeight() {
        return displayHeight;
    }

    public boolean animated() {
        return frameCount > 1;
    }

    /** Where the current frame sits in the atlas. */
    public record Frame(Identifier texture, float u, float v, int frameWidth, int frameHeight,
                        int textureWidth, int textureHeight) {
        /** The frame as a design system draws it. */
        public dev.rtmkrptn.modernchat.element.Picture picture() {
            return new dev.rtmkrptn.modernchat.element.Picture(texture, u, v, frameWidth, frameHeight, textureWidth, textureHeight);
        }
    }

    /**
     * The frame to draw now, or {@code null} if there is no texture. Each GIF decides once per
     * rendered frame whether it may animate; past the global cap it holds its first frame.
     */
    public @Nullable Frame currentFrame(int maxAnimating) {
        if (state != State.READY || texture == null) return null;
        long now = System.currentTimeMillis();
        lastDrawnMs = now;
        if (external != null) external.onDrawn(uri);
        int index = 0;
        if (frameCount > 1) {
            long frame = ChatRenderState.frame();
            if (animationDecisionFrame != frame) {
                animationDecisionFrame = frame;
                animatingThisFrame = ChatRenderState.tryClaimAnimationSlot(maxAnimating);
            }
            if (animatingThisFrame) index = frameAt(now);
        }
        return new Frame(texture,
                (index % columns) * frameWidth,
                (index / columns) * frameHeight,
                frameWidth, frameHeight, textureWidth, textureHeight);
    }

    /**
     * Another mod's media as the stage draws it outside the chat (see MediaStage): its texture as
     * it is now; the mod is told it was drawn. Null without a texture.
     */
    public @Nullable Frame stageFrame() {
        if (state != State.READY || texture == null) return null;
        lastDrawnMs = System.currentTimeMillis();
        if (external != null) external.onDrawn(uri);
        return new Frame(texture, 0, 0, frameWidth, frameHeight, textureWidth, textureHeight);
    }

    /** This media as an element: its shape, framing and what its mod shows over it now. */
    public dev.rtmkrptn.modernchat.element.Media element() {
        if (external == null) return animated() ? ANIMATED : dev.rtmkrptn.modernchat.element.Media.PLAIN;
        return new dev.rtmkrptn.modernchat.element.Media(external.shape(uri),
                external.bare(uri) ? dev.rtmkrptn.modernchat.element.Media.Framing.BARE
                        : dev.rtmkrptn.modernchat.element.Media.Framing.IN_SURFACE,
                external.overlays(uri));
    }

    private static final dev.rtmkrptn.modernchat.element.Media ANIMATED = new dev.rtmkrptn.modernchat.element.Media(
            dev.rtmkrptn.modernchat.element.Media.Shape.RECT, dev.rtmkrptn.modernchat.element.Media.Framing.IN_SURFACE,
            java.util.List.of(new dev.rtmkrptn.modernchat.element.Media.Animated()));

    /** Index of the frame to show at {@code nowMs}. */
    int frameAt(long nowMs) {
        if (frameCount <= 1) return 0;
        int loop = frameEnds[frameCount - 1];
        if (loop <= 0) return 0;
        long t = Math.floorMod(nowMs - animationStartMs, loop);
        for (int i = 0; i < frameCount; i++) {
            if (t < frameEnds[i]) return i;
        }
        return frameCount - 1;
    }
}
