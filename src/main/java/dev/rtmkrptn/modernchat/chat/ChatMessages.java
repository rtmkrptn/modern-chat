package dev.rtmkrptn.modernchat.chat;

import dev.rtmkrptn.modernchat.ModernChatClient;
import dev.rtmkrptn.modernchat.config.ModernChatConfig;
import dev.rtmkrptn.modernchat.design.Design;
import dev.rtmkrptn.modernchat.design.Look;
import dev.rtmkrptn.modernchat.render.ChatRenderState;
import dev.rtmkrptn.modernchat.render.MediaSpacer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * The chat's messages as Modern Chat knows them: who sent each one, which run (card) it belongs to,
 * and how it was laid out. How they look is up to the design system ({@link Design}); this only
 * holds the facts every system draws from.
 *
 * <p>Vanilla gives every chat line the same 9px slot; the gaps a system asks for are made by
 * shifting each line up by the gaps below it, and sideways to its surface, which vanilla's own
 * hover and click lookups then follow.
 */
public final class ChatMessages {
    /** Vanilla keys for game events (joins, deaths, advancements, command replies). */
    private static final List<String> SERVICE_KEYS = List.of(
            "multiplayer.player.", "death.", "chat.type.advancement.", "commands.");

    /** Who a message is from, for its card. */
    public enum Kind { OWN, INCOMING, PLAIN, SERVICE }

    /**
     * What we know about a message beyond its text. Keyed by the message's content.
     *
     * @param stacked the previous message was from the same player, moments ago: this one joins
     *                that one's card (or run of bubbles), without its own head and name
     * @param group   the card this message is part of; {@code index} is its place in it
     * @param bare    its media is shown bare (see ChatMediaSources.Source#bare): no surface, no run
     */
    public record Meta(@Nullable UUID sender, @Nullable String senderName, int accent, long receivedMs, boolean stacked,
                       Group group, int index, Kind kind, boolean sameMinuteAsAbove, boolean bare) {
        public boolean headed() {
            return sender != null;
        }

        public String time() {
            return format(receivedMs);
        }

        /** When the card (run) this message is part of started. */
        public String groupTime() {
            return format(group.startMs != 0 ? group.startMs : receivedMs);
        }
    }

    /**
     * A run of messages from one player that share a card. Holds no references to the messages,
     * so it never keeps them alive: just how many there are and each one's text width.
     */
    public static final class Group {
        private final List<Integer> widths = new java.util.ArrayList<>();
        private int size = 1;
        /** Width of the first message's first line: the modern card's time goes after it. */
        private int firstLineWidth;
        private long startMs;
        /** GUI tick the newest message of the group arrived: the whole group fades from then. */
        private int lastAddedTick = Integer.MIN_VALUE;

        public int size() {
            return size;
        }

        /** GUI tick the group's newest message arrived. */
        public int lastArrival() {
            return lastAddedTick;
        }

        /** Width of the first message's first line. */
        public long startMs() {
            return startMs;
        }

        public int firstLineWidth() {
            return firstLineWidth;
        }

        synchronized void setWidth(int index, int width) {
            while (widths.size() <= index) widths.add(0);
            widths.set(index, width);
        }

        public synchronized int maxWidth() {
            int max = 0;
            for (int w : widths) max = Math.max(max, w);
            return max;
        }
    }

    /**
     * Layout facts gathered when a message is split into lines; widths are from the text start.
     *
     * @param contentWidth a messenger bubble's inside width: the widest line, and room for the time
     */
    public record Layout(FormattedCharSequence firstLine, int firstLineWidth, int maxWidth, int contentWidth) {
    }

    // Keyed by identity, not equals(): two identical messages ("g", "g") are separate messages,
    // each with its own place in its card.
    private static final Map<Component, Meta> META = new com.google.common.collect.MapMaker().weakKeys().makeMap();
    private static final Map<GuiMessage, Layout> LAYOUT = new com.google.common.collect.MapMaker().weakKeys().makeMap();
    private static @Nullable Meta last;
    /**
     * Counts joins to a world or server. A run never spans two: what was said before leaving
     * stays apart from what is said after coming back, however soon.
     */
    private static int session;

    /** A world or server was joined: the next message starts a run of its own. */
    public static void newSession() {
        session++;
        last = null;
    }

    private ChatMessages() {
    }

    private static String format(long ms) {
        return dev.rtmkrptn.modernchat.element.Timing.format(ms);
    }

    /** Whether the chat style restyles messages (Modern, Messenger; not Classic). */
    static boolean enabled() {
        return Design.current().restyles();
    }

    // ---- incoming text ----------------------------------------------------------------------

    public record Restyled(Component content, Meta meta) {
    }

    /** Turns {@code <Name> message} into a coloured name and the message, and notes the sender. */
    public static Restyled restyle(Component message) {
        long now = System.currentTimeMillis();
        Meta previous = last;
        Restyled result = restyle(message, now, previous);
        last = result.meta();
        return result;
    }

    private static Restyled restyle(Component message, long now, @Nullable Meta previous) {
        if (enabled() && message.getContents() instanceof TranslatableContents tr && "chat.type.text".equals(tr.getKey())
                && tr.getArgs().length == 2 && message.getSiblings().isEmpty()) {
            Component name = asComponent(tr.getArgs()[0]);
            Component body = asComponent(tr.getArgs()[1]);
            Integer color = name.getStyle().getColor() == null ? null : name.getStyle().getColor().getValue();
            return player(message.getStyle(), name, color, body, senderOf(name), name.getString(), now, previous);
        }
        boolean service = isService(message);
        if (enabled() && !service) {
            // A server's own chat format: "[Rank] Name » text", the player found in the text.
            ServerChat.Parsed parsed = ServerChat.parse(message);
            if (parsed != null) {
                String text = message.getString();
                Component header = ModernChatConfig.get().antiJunk
                        ? ServerChat.slice(message, parsed.nameStart(), parsed.nameEnd())
                        : ServerChat.slice(message, 0, ServerChat.trimEnd(text, parsed.bodyStart()));
                Component body = ServerChat.slice(message, ServerChat.skipSpaces(text, parsed.bodyStart()), text.length());
                return player(Style.EMPTY, header, ServerChat.colorAt(message, parsed.nameStart()), body,
                        parsed.sender(), parsed.name(), now, previous);
            }
        }
        Kind kind = service ? Kind.SERVICE : Kind.PLAIN;
        return new Restyled(message, new Meta(null, null, 0, now, false, new Group(), 0, kind, false, false));
    }

    /**
     * A player's message: the name (or the whole sender part, ranks and all), coloured, then the
     * text. {@code color} is the colour the server gave the name, if any.
     */
    private static Restyled player(Style style, Component name, @Nullable Integer color, Component body,
                                   @Nullable UUID sender, String plainName, long now, @Nullable Meta previous) {
        MutableComponent coloredName = name.copy();
        int accent;
        if (color == null) {
            accent = colorFor(plainName);
            coloredName.withColor(accent);
        } else {
            accent = color;
        }
        var player = Minecraft.getInstance().player;
        boolean own = player != null && (sender != null && sender.equals(player.getUUID())
                || plainName.equalsIgnoreCase(player.getGameProfile().name()));
        Kind kind = own ? Kind.OWN : Kind.INCOMING;
        long window = ModernChatConfig.get().groupWindowSeconds * 1000L;
        // Bare media (a round video) stands alone: it neither joins a run nor lets one join it.
        boolean bare = dev.rtmkrptn.modernchat.media.MediaLinks.bare(body);
        boolean stacked = window > 0 && sender != null && previous != null && sender.equals(previous.sender())
                && now - previous.receivedMs() <= window && !bare && !previous.bare();
        Group group = stacked ? previous.group() : new Group();
        int index = stacked ? previous.index() + 1 : 0;
        if (stacked) group.size = index + 1;
        // Name, a space, message. Kept as three parts so the layout can drop or move the name.
        MutableComponent out = Component.empty().withStyle(style)
                .append(coloredName)
                .append(Component.literal(" "))
                .append(body);
        // In a run, a bubble whose minute matches the one above leaves its time out.
        boolean sameMinute = stacked && previous.time().equals(format(now));
        return new Restyled(out, new Meta(sender, plainName, accent, now, stacked, group, index, kind, sameMinute, bare));
    }

    private static boolean isService(Component message) {
        if (!(message.getContents() instanceof TranslatableContents tr)) return false;
        for (String prefix : SERVICE_KEYS) {
            if (tr.getKey().startsWith(prefix)) return true;
        }
        return false;
    }

    /** A message as it arrived, before Modern Chat restyled it, and when. */
    private record Original(Component message, long receivedMs, int session) {
    }

    private static final Map<Component, Original> ORIGINAL = new com.google.common.collect.MapMaker().weakKeys().makeMap();

    /**
     * Remembers {@code meta} for the content the chat will actually hold, and the message it was
     * made from, so a change of look can rebuild it (see {@link #restyleAll}).
     */
    public static void remember(Component finalContent, Meta meta, Component original) {
        META.put(finalContent, meta);
        ORIGINAL.put(finalContent, new Original(original, meta.receivedMs(), session));
    }

    /**
     * Rebuilds every message in chat for the current look, from the message as it arrived:
     * messages received in Classic get names, heads and cards in Modern, and back. Keeps each
     * message's time, signature and place.
     */
    public static void restyleAll() {
        List<GuiMessage> all = ((dev.rtmkrptn.modernchat.mixin.ChatComponentAccessor) dev.rtmkrptn.modernchat.compat.Mc.chat())
                .modernchat$allMessages();
        Meta previous = null;
        int previousSession = session;
        for (int i = all.size() - 1; i >= 0; i--) { // oldest first, so runs join as they did
            GuiMessage message = all.get(i);
            Original original = ORIGINAL.get(message.content());
            if (original == null) {
                previous = META.get(message.content());
                continue;
            }
            // Nor across a rejoin.
            if (original.session() != previousSession) previous = null;
            Restyled restyled = restyle(original.message(), original.receivedMs(), previous);
            Component out = dev.rtmkrptn.modernchat.media.MediaLinks.decorateIncoming(restyled.content());
            META.put(out, restyled.meta());
            ORIGINAL.put(out, original);
            previousSession = original.session();
            all.set(i, new GuiMessage(message.addedTime(), out, message.signature(), message.source(), message.tag()));
            previous = restyled.meta();
        }
        last = previous;
        dev.rtmkrptn.modernchat.ModernChatClient.refreshChatLayout();
    }

    public static @Nullable Meta meta(Component content) {
        return META.get(content);
    }

    private static Component asComponent(Object arg) {
        return arg instanceof Component c ? c : Component.literal(String.valueOf(arg));
    }

    /** Vanilla puts the sender's UUID in the name's hover tooltip. */
    private static @Nullable UUID senderOf(Component name) {
        return dev.rtmkrptn.modernchat.compat.Mc.visit(name, (style, text) -> style.getHoverEvent() instanceof HoverEvent.ShowEntity(HoverEvent.EntityTooltipInfo info)
                ? Optional.of(info.uuid) : Optional.<UUID>empty(), Style.EMPTY).orElse(null);
    }

    static int colorFor(String name) {
        int[] colors = dev.rtmkrptn.modernchat.design.Palette.NAME_COLORS;
        return colors[Math.floorMod(name.hashCode(), colors.length)];
    }

    // ---- layout -----------------------------------------------------------------------------

    public static Kind kindOf(@Nullable Meta meta) {
        return meta == null ? Kind.PLAIN : meta.kind();
    }

    /** Whether this chat message is the player's own. */
    public static boolean isOwn(Component content) {
        return own(META.get(content));
    }

    public static boolean own(@Nullable Meta meta) {
        return meta != null && meta.kind() == Kind.OWN;
    }

    /** Chat-local width of the chat area, as vanilla works it out for drawing. */
    public static int chatWidth() {
        Minecraft mc = Minecraft.getInstance();
        return Mth.ceil(ChatComponent.getWidth(dev.rtmkrptn.modernchat.design.theme.Themes.chatWidthValue()) / (float) dev.rtmkrptn.modernchat.design.theme.Themes.chatScale());
    }

    public static boolean chatOpen() {
        return dev.rtmkrptn.modernchat.compat.Mc.screen() instanceof ChatScreen;
    }

    /**
     * Width of the one-space indent vanilla puts at the start of wrapped continuation lines, or 0.
     * The line is left as it is; instead it is placed this much further left.
     */
    public static int leadingSpace(FormattedCharSequence line) {
        if (line instanceof MediaSpacer) return 0;
        int[] first = {-1};
        line.accept((i, style, cp) -> {
            first[0] = cp;
            return false;
        });
        return first[0] == ' ' ? Minecraft.getInstance().font.width(" ") : 0;
    }

    public static void rememberLayout(GuiMessage message, FormattedCharSequence first, int firstWidth, int maxWidth,
                                      int lastWidth, boolean lastIsPicture, boolean timeRow) {
        int content = dev.rtmkrptn.modernchat.module.feed.Feed.contentWidth(message.content(), maxWidth, lastWidth, lastIsPicture, timeRow);
        LAYOUT.put(message, new Layout(first, firstWidth, maxWidth, content));
        Meta meta = META.get(message.content());
        if (meta != null) {
            meta.group().setWidth(meta.index(), maxWidth);
            meta.group().lastAddedTick = Math.max(meta.group().lastAddedTick, message.addedTime());
            if (meta.index() == 0) {
                meta.group().firstLineWidth = firstWidth;
                meta.group().startMs = meta.receivedMs();
            }
        }
    }

    /** A player's chat message, not one from the server or the game. */
    public static boolean fromPlayer(GuiMessage message) {
        if (message.source() == net.minecraft.client.multiplayer.chat.GuiMessageSource.PLAYER) return true;
        Kind kind = kindOf(META.get(message.content()));
        return kind == Kind.OWN || kind == Kind.INCOMING;
    }

    /** A newer message continues this one's card below it. */
    public static boolean joinedBelow(@Nullable Meta meta) {
        return meta != null && meta.index() < meta.group().size() - 1;
    }

    /** This message continues an older one's card above it. */
    public static boolean joinedAbove(@Nullable Meta meta) {
        return meta != null && meta.stacked();
    }

    /** The layout facts of a message, once it has been split into lines. */
    public static @Nullable Layout layout(GuiMessage message) {
        return LAYOUT.get(message);
    }

    /** For settings: the label of the current style. */
    public static Component lookLabel() {
        return dev.rtmkrptn.modernchat.Lang.c(Design.current().look().label);
    }

    /** For tests: switches the style by name. */
    public static void setLook(String name) {
        ModernChatConfig.get().chatStyle = Look.parse(name).name().toLowerCase(Locale.ROOT);
        dev.rtmkrptn.modernchat.ModernChatClient.refreshChatLayout();
    }
}
