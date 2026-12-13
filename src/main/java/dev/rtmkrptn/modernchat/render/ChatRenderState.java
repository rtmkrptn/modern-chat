package dev.rtmkrptn.modernchat.render;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Style;
import org.joml.Vector2f;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Holds the extractor for the duration of one public
 * {@code ChatComponent.extractRenderState(...)} call. The per-line hook only draws while this is
 * set, so the clickable-text pass ({@code captureClickableText}), which walks the same lines with
 * a different graphics access, never draws media.
 *
 * <p>Render-thread only.
 */
public final class ChatRenderState {
    private static @Nullable GuiGraphicsExtractor graphics;
    private static long frame;
    private static int animatingThisFrame;

    private ChatRenderState() {
    }

    /** A slice of a picture drawn this frame, in screen coordinates, and what clicking it does. */
    public record DrawnPicture(float left, float top, float right, float bottom, Style link) {
        public boolean contains(double x, double y) {
            return x >= left && x < right && y >= top && y < bottom;
        }
    }

    private static final List<DrawnPicture> drawn = new ArrayList<>();

    public static void begin(GuiGraphicsExtractor g) {
        // A frame that ended early (chat hidden) never reached end(): its rebuild runs now, before
        // anything is drawn.
        finishDrawing();
        graphics = g;
        frame++;
        animatingThisFrame = 0;
        drawn.clear();
    }

    /** Records a drawn slice; {@code x0..y1} are in the current pose's coordinates. */
    public static void recordPicture(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, Style link) {
        Vector2f a = g.pose().transformPosition(x0, y0, new Vector2f());
        Vector2f b = g.pose().transformPosition(x1, y1, new Vector2f());
        float left = Math.min(a.x, b.x), top = Math.min(a.y, b.y), right = Math.max(a.x, b.x), bottom = Math.max(a.y, b.y);
        // Only what shows can be clicked: not the part cut off at the chat's edge or by a closing place.
        var clip = dev.rtmkrptn.modernchat.chat.ChatLayoutState.textClip();
        if (clip != null) {
            left = Math.max(left, clip.left());
            top = Math.max(top, clip.top());
            right = Math.min(right, clip.right());
            bottom = Math.min(bottom, clip.bottom());
            if (right <= left || bottom <= top) return;
        }
        drawn.add(new DrawnPicture(left, top, right, bottom, link));
    }

    /** The picture under the mouse in the last drawn chat frame, if any. */
    public static @Nullable DrawnPicture pictureAt(double x, double y) {
        for (DrawnPicture p : drawn) if (p.contains(x, y)) return p;
        return null;
    }

    public static List<DrawnPicture> drawnPictures() {
        return List.copyOf(drawn);
    }

    public static void end() {
        finishDrawing();
    }

    /** Whether the chat is drawing now: its lines must stay as they are until it has finished. */
    public static boolean drawing() {
        return graphics != null;
    }

    /** The chat's lines are to be rebuilt once it has finished drawing. */
    public static void rebuildAfterDrawing() {
        rebuildAsked = true;
    }

    private static boolean rebuildAsked;

    private static void finishDrawing() {
        graphics = null;
        if (rebuildAsked) {
            rebuildAsked = false;
            dev.rtmkrptn.modernchat.ModernChatClient.refreshChatLayout();
        }
    }

    public static @Nullable GuiGraphicsExtractor graphics() {
        return graphics;
    }

    public static long frame() {
        return frame;
    }

    /** Claims one of the global animation slots for this frame. */
    public static boolean tryClaimAnimationSlot(int cap) {
        if (animatingThisFrame >= cap) return false;
        animatingThisFrame++;
        return true;
    }
}
