package dev.rtmkrptn.modernchat.module.stage;

import dev.rtmkrptn.modernchat.api.ChatMediaSources;
import dev.rtmkrptn.modernchat.chat.ChatMessages;
import dev.rtmkrptn.modernchat.chat.MessageLife;
import dev.rtmkrptn.modernchat.design.Design;
import dev.rtmkrptn.modernchat.design.DesignSystem;
import dev.rtmkrptn.modernchat.design.motion.Anim;
import dev.rtmkrptn.modernchat.design.motion.MessagePose;
import dev.rtmkrptn.modernchat.design.motion.Motion;
import dev.rtmkrptn.modernchat.design.motion.Movement;
import dev.rtmkrptn.modernchat.element.Role;
import dev.rtmkrptn.modernchat.media.MediaRef;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.util.ARGB;
import org.joml.Vector2f;
import org.jspecify.annotations.Nullable;

import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * The stage: the one owner of media that may live outside its message (a round video kept on
 * screen under the closed chat). Such media is never drawn by two things at once, and never
 * missing between them: the chat and the dock only say where it belongs now (its <i>anchor</i>,
 * with their own motion and fade already in it); the stage picks one place each frame and draws
 * it there. Changing place, it moves from where it was drawn last to the new anchor along the
 * design system's curve, so every hand-off is one continuous movement.
 *
 * <ul>
 *   <li><b>Chat</b>: the chat holds the message (open chat, or the closed chat before the
 *       message's time is up). The chat draws it, as any picture, clipped and animated with its
 *       message.</li>
 *   <li><b>Dock</b>: the chat no longer holds it, chat is closed, and its mod asks to keep it on
 *       screen ({@link ChatMediaSources.Source#keepOnScreen}). It sits under the closed chat,
 *       which keeps room for it.</li>
 *   <li><b>Away</b>: it was in the dock and is no longer wanted there: it leaves as the design
 *       system's exit movement says, then the dock closes.</li>
 * </ul>
 * Media whose mod never asks to keep it on screen is left to the chat entirely. Render thread only.
 */
public final class MediaStage {
    /** Where media is now. */
    public enum Place { CHAT, DOCK, AWAY }

    /** A rectangle in GUI coordinates, and how visible. */
    private record Box(float x, float y, float w, float h, float alpha) {
        Box toward(Box to, float t) {
            return new Box(x + (to.x - x) * t, y + (to.y - y) * t, w + (to.w - w) * t, h + (to.h - h) * t,
                    alpha + (to.alpha - alpha) * t);
        }
    }

    private static final class Item {
        final MediaRef ref;
        Place place = Place.CHAT;
        /** The chat's anchor, the frame it was given in, and whether the chat holds the message. */
        @Nullable Box anchor;
        long anchorFrame = -1;
        boolean chatHolds;
        /** Where it was drawn last, by the chat or the stage. */
        @Nullable Box drawn;
        /** A move between places: from where, and how far along (0 to 1). */
        @Nullable Box from;
        final Anim move = new Anim(1);
        /** Leaving the dock: how far along (0 to 1). */
        final Anim away = new Anim(0);
        /** Times it was drawn this frame, by the chat and the stage, and the fewest and most since asked. */
        int draws;
        int fewestDraws = Integer.MAX_VALUE;
        int mostDraws;

        Item(MediaRef ref) {
            this.ref = ref;
        }

        boolean moving() {
            return from != null;
        }
    }

    private static final Map<MediaRef, Item> ITEMS = new IdentityHashMap<>();
    /** Chat drawing passes so far; anchors count only in the pass they were given in. */
    private static long frame;
    private static long lastNanos;
    /** Height the dock takes now, in GUI pixels. */
    private static int dockHeight;

    private MediaStage() {
    }

    // ---- the chat ---------------------------------------------------------------------------

    /**
     * The chat is about to draw {@code ref} at ({@code x}, {@code y}), {@code w} by {@code h} in the
     * current pose, at {@code alpha}, as part of {@code message}. Returns whether the chat should
     * draw it: false while the stage has it elsewhere (its place in the message stays empty).
     */
    public static boolean chatAnchor(GuiGraphicsExtractor g, MediaRef ref, @Nullable GuiMessage message,
                                     int x, int y, int w, int h, float alpha) {
        Item item = ITEMS.get(ref);
        if (item == null) {
            if (!keep(ref)) return true;
            item = new Item(ref);
            ITEMS.put(ref, item);
        }
        Vector2f a = g.pose().transformPosition(x, y, new Vector2f());
        Vector2f b = g.pose().transformPosition(x + w, y + h, new Vector2f());
        item.anchor = new Box(a.x, a.y, b.x - a.x, b.y - a.y, alpha);
        item.anchorFrame = frame;
        // Open chat holds every message it draws; the closed chat only those whose time is not up
        // (one that has timed out it would just fade away).
        item.chatHolds = ChatMessages.chatOpen() || message != null && MessageLife.inClosedChat(message);
        // Decided here, before the chat draws: a chat that no longer holds it gives it up this
        // very frame, and the stage takes it from this anchor, so it is never drawn twice.
        boolean settledHere = item.place == Place.CHAT && !item.moving();
        if (settledHere) item.drawn = item.anchor;
        boolean chatDraws = settledHere && item.chatHolds;
        if (chatDraws) item.draws++;
        return chatDraws;
    }

    /** Whether the chat draws {@code ref} now (for the bands of a picture after its first). */
    public static boolean chatDraws(MediaRef ref) {
        Item item = ITEMS.get(ref);
        return item == null || item.place == Place.CHAT && !item.moving() && item.chatHolds;
    }

    // ---- each frame, after the chat ---------------------------------------------------------

    /** Picks each media's place for this frame and draws what the chat does not. */
    public static void draw(GuiGraphicsExtractor g) {
        long now = System.nanoTime();
        float dt = Motion.since(lastNanos, now);
        lastNanos = now;
        DesignSystem design = Design.current();
        int height = 0;
        for (Iterator<Item> it = ITEMS.values().iterator(); it.hasNext(); ) {
            Item item = it.next();
            int chatDraws = item.draws;
            item.draws = 0;
            Place target = target(item);
            if (target == null) {
                it.remove();
                continue;
            }
            if (target != item.place) {
                item.from = item.drawn;
                item.place = target;
                if (target == Place.AWAY) item.away.snap(0);
                if (item.from == null) item.from = dockBox(item);
                item.move.snap(0);
            }
            item.move.target(1);
            item.move.step(dt, design.motion().place());
            if (item.place == Place.AWAY) {
                item.away.target(1);
                item.away.step(dt, design.motion().exit());
            }
            if (item.place != Place.CHAT) height = Math.max(height, Math.round(dockBox(item).h()));
            Box to = item.place == Place.CHAT ? item.anchor : dockBox(item);
            if (item.moving()) {
                // On the way between places: the stage draws it, the last step included; once
                // arrived in the chat, the chat draws it from the next frame.
                Box at = to == null ? item.from : item.from.toward(to, Math.clamp(item.move.value(), 0, 1));
                if (item.move.settled()) item.from = null;
                drawAt(g, design, item, at);
            } else if (item.place != Place.CHAT) {
                drawAt(g, design, item, to);
            }
            // Drawn once a frame, never twice and never missing, while it is on screen (in the
            // chat but scrolled out of sight, it is on screen nowhere).
            boolean onScreen = item.place != Place.CHAT || item.anchorFrame == frame || item.moving() || chatDraws > 0;
            int draws = chatDraws + item.draws;
            item.draws = 0;
            if (onScreen) {
                item.fewestDraws = Math.min(item.fewestDraws, draws);
                item.mostDraws = Math.max(item.mostDraws, draws);
            }
        }
        dockHeight = height;
        frame++;
    }

    /** Where {@code item} belongs this frame, or null when the stage can let it go. */
    private static @Nullable Place target(Item item) {
        boolean anchored = item.anchorFrame == frame;
        if (anchored && item.chatHolds) return Place.CHAT;
        if (keep(item.ref) && !ChatMessages.chatOpen()) return Place.DOCK;
        if (item.place == Place.DOCK || item.place == Place.AWAY) {
            return item.place == Place.AWAY && item.away.settled() && !item.moving() ? null : Place.AWAY;
        }
        // In the chat and not wanted elsewhere: the chat has it, as any picture.
        return anchored || item.moving() || keep(item.ref) ? Place.CHAT : null;
    }

    private static boolean keep(MediaRef ref) {
        ChatMediaSources.Source source = ChatMediaSources.get(ref.uri);
        return source != null && source.keepOnScreen(ref.uri);
    }

    /** The dock's place for {@code item}: in the column open chat showed it in, under the closed chat. */
    private static Box dockBox(Item item) {
        var slot = dev.rtmkrptn.modernchat.api.ChatHud.slot(item.ref.uri);
        float w = item.ref.displayWidth() * slot.scale(), h = item.ref.displayHeight() * slot.scale();
        return new Box(slot.x(), slot.bottom() - h, w, h, 1);
    }

    /** Draws the media at {@code box}, with what its mod shows over it; leaving, as the exit movement says. */
    private static void drawAt(GuiGraphicsExtractor g, DesignSystem design, Item item, Box box) {
        item.drawn = box;
        MediaRef.Frame tex = item.ref.stageFrame();
        if (tex == null || box.alpha() <= 0) return;
        item.draws++;
        float alpha = box.alpha();
        float dx = 0;
        if (item.place == Place.AWAY) {
            float p = Math.clamp(item.away.value(), 0, 1);
            Movement exit = design.animations().exit().of(role(item));
            MessagePose pose = exit.pose(p, Movement.Subject.of(role(item) == Role.OWN, 0), design.values());
            dx = pose.dx();
            // The exit movement says where it goes; it fades as it leaves, as a message does.
            alpha *= pose.alpha() * (1 - p);
        }
        int w = item.ref.displayWidth(), h = item.ref.displayHeight();
        g.pose().pushMatrix();
        g.pose().translate(box.x() + dx, box.y());
        g.pose().scale(box.w() / w, box.h() / h);
        g.blit(dev.rtmkrptn.modernchat.compat.Mc.GUI_TEXTURED, tex.texture(), 0, 0, tex.u(), tex.v(), w, h,
                tex.frameWidth(), tex.frameHeight(), tex.textureWidth(), tex.textureHeight(), ARGB.white(alpha));
        design.drawMediaOverlays(g, item.ref.element(), 0, 0, w, h, alpha);
        g.pose().popMatrix();
    }

    private static Role role(Item item) {
        GuiMessage message = item.ref.message();
        ChatMessages.Meta meta = message == null ? null : ChatMessages.meta(message.content());
        return ChatMessages.own(meta) ? Role.OWN : Role.OTHER;
    }

    // ---- for the dock and other mods --------------------------------------------------------

    /** Height the dock takes under the closed chat now, in GUI pixels (0: none). */
    public static int dockHeight() {
        return dockHeight;
    }

    /** Where {@code ref} is now, or null when the stage does not have it (the chat alone does). */
    public static @Nullable Place place(MediaRef ref) {
        Item item = ITEMS.get(ref);
        return item == null ? null : item.place;
    }

    /**
     * The fewest and most times {@code ref} was drawn in one frame since the last call: 1 and 1
     * when every hand-off went right. {0, 0} when the stage has not had it.
     */
    public static int[] drawsSinceAsked(MediaRef ref) {
        Item item = ITEMS.get(ref);
        if (item == null || item.mostDraws == 0 && item.fewestDraws == Integer.MAX_VALUE) return new int[] {0, 0};
        int[] range = {item.fewestDraws, item.mostDraws};
        item.fewestDraws = Integer.MAX_VALUE;
        item.mostDraws = 0;
        return range;
    }

    /** Chat was cleared or the world left: nothing is kept. */
    public static void clear() {
        ITEMS.clear();
        dockHeight = 0;
    }
}
