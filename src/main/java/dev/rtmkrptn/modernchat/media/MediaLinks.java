package dev.rtmkrptn.modernchat.media;

import dev.rtmkrptn.modernchat.ModernChatClient;
import dev.rtmkrptn.modernchat.config.ModernChatConfig;
import dev.rtmkrptn.modernchat.render.MediaSpacer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;

import java.net.URI;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Map;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The text side of inline media.
 *
 * <p>Incoming: find HTTPS links in a message and tag the message with a marker carrying a
 * {@link ClickEvent.Custom} with id {@code modernchat:media} per link, or remember its pictures
 * without one. How a picture shows is the player's choice (mediaMode): in place of the link,
 * as a preview while the link is hovered, or not at all. All of it exists only on this client;
 * the server never sees it, and players without the mod see the plain link.
 *
 * <p>Layout: when the message is split into lines, a link whose picture stands in for it is left
 * out of the text, and {@link MediaSpacer} lines are appended to make room for the picture.
 * The spacers carry the link, so clicking the picture opens it (see ChatScreenMixin).
 */
public final class MediaLinks {
    public static final Identifier CLICK_ID = Identifier.fromNamespaceAndPath(ModernChatClient.MOD_ID, "media");

    /**
     * An HTTPS link, or a bare address with no scheme ({@code site.com/page}, {@code www.site.com},
     * {@code youtu.be/...}), which is read as HTTPS. A bare address needs a path, {@code www.} or a
     * well-known ending, so text like {@code file.txt} or {@code 1.21.4} stays text.
     */
    private static final Pattern URL = Pattern.compile(
            "https://[^\\s<>\"'\\u00a7]+"
                    + "|(?<![\\w@./:\\-])((?:www\\.)?(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)+([a-z]{2,24}))(?::\\d{1,5})?(/[^\\s<>\"'\\u00a7]*)?",
            Pattern.CASE_INSENSITIVE);

    private static final Set<String> KNOWN_ENDINGS = Set.of(
            "com", "net", "org", "io", "gg", "dev", "app", "me", "co", "ru", "su", "ua", "by", "kz", "de", "fr", "uk",
            "eu", "us", "ca", "it", "es", "pl", "nl", "br", "jp", "cn", "tv", "xyz", "info", "site", "online", "pro",
            "ly", "be", "to", "fm", "cc", "ai", "gl", "link", "page", "blog", "wiki", "edu", "gov", "biz");

    /** The link a match stands for: the address itself, or https:// plus a bare address. */
    private static @Nullable String linkOf(Matcher m) {
        String text = trimTrailingPunctuation(m.group());
        if (m.group(1) == null) return text;
        boolean path = m.group(3) != null && m.group(3).length() > 1;
        boolean www = m.group(1).regionMatches(true, 0, "www.", 0, 4);
        if (!path && !www && !KNOWN_ENDINGS.contains(m.group(2).toLowerCase(java.util.Locale.ROOT))) return null;
        return text;
    }

    private MediaLinks() {
    }

    /** Returns the message with media markers appended, or the same instance if it has none. */
    public static Component decorateIncoming(Component message) {
        ModernChatConfig config = ModernChatConfig.get();
        if (config.maxMediaPerMessage <= 0 || alreadyDecorated(message)) return message;

        Set<URI> found = new LinkedHashSet<>();
        // Links made clickable by the server...
        dev.rtmkrptn.modernchat.compat.Mc.visit(message, (style, text) -> {
            if (style.getClickEvent() instanceof ClickEvent.OpenUrl(URI uri)) found.add(uri);
            return Optional.empty();
        }, Style.EMPTY);
        // ...and bare links typed by players.
        // A bare address (no https://) keeps its own text in the message; the link it opens is HTTPS.
        java.util.Map<URI, String> shownAs = new java.util.HashMap<>();
        Matcher m = URL.matcher(message.getString());
        while (m.find()) {
            String text = linkOf(m);
            if (text == null) continue;
            boolean bare = m.group(1) != null;
            URI uri = parse(bare ? "https://" + text : text);
            if (uri == null) continue;
            found.add(uri);
            if (bare) shownAs.putIfAbsent(uri, text);
        }

        List<URI> links = new ArrayList<>();
        for (URI uri : found) {
            if (MediaFetcher.isLoadableScheme(uri) || dev.rtmkrptn.modernchat.api.ChatMediaSources.handles(uri)) links.add(uri);
        }
        if (links.isEmpty()) return message;

        // Every message remembers its pictures, whatever the mode, so switching the mode later
        // re-shows old messages too: in place of the link, on hover, or not at all. Nothing is
        // fetched unless the mode shows it. The links themselves become real, clickable links.
        MutableComponent out = withLinksStyled(message, links, shownAs);
        List<MediaRef> refs = new ArrayList<>();
        for (URI uri : links) {
            if (refs.size() >= config.maxMediaPerMessage) break;
            refs.add(MediaRegistry.register(uri));
        }
        SILENT.put(out, List.copyOf(refs));
        for (MediaRef ref : refs) if (inline(ref)) MediaRegistry.requestLoad(ref);
        return out;
    }

    /**
     * How this link shows: a picture follows the picture mode ("inline", "hover", "link"), a web
     * page the web preview mode ("inline", "hover", "off"). Until loaded, which one it is is
     * guessed from the address.
     */
    public static String modeFor(MediaRef ref) {
        ModernChatConfig config = ModernChatConfig.get();
        return ref.isPage() ? config.webPreviewMode : config.mediaMode;
    }

    /** Whether this link's picture or preview card shows in chat under or in place of it. */
    public static boolean inline(MediaRef ref) {
        return "inline".equals(modeFor(ref));
    }

    /** Whether this link's picture or preview card shows while the link is hovered. */
    public static boolean onHover(MediaRef ref) {
        return "hover".equals(modeFor(ref));
    }

    /**
     * After the picture mode changes: loads the pictures of messages already in chat if they now
     * show in place of their links, and lays chat out again, so old messages follow the new mode.
     */
    public static void onModeChanged() {
        for (List<MediaRef> refs : SILENT.values()) {
            for (MediaRef ref : refs) {
                if (!inline(ref)) continue;
                if (ref.state() == MediaRef.State.IDLE || ref.state() == MediaRef.State.EVICTED) MediaRegistry.requestLoad(ref);
            }
        }
        ModernChatClient.refreshChatLayout();
    }

    /** The link colour for previewable links: the same blue as links elsewhere in Modern Chat. */
    private static final int LINK_RGB = 0x7FA6FF;

    /**
     * The message with each of {@code links} shown as a link: blue, underlined, opening the page
     * on click (through vanilla's "open this link?" screen). Links the server already made
     * clickable keep their own click and get the look.
     */
    static MutableComponent withLinksStyled(Component message, List<URI> links, java.util.Map<URI, String> shownAs) {
        List<Style> styles = new ArrayList<>();
        StringBuilder text = new StringBuilder();
        List<Integer> owner = new ArrayList<>();
        dev.rtmkrptn.modernchat.compat.Mc.visit(message, (style, piece) -> {
            int index = styles.size();
            styles.add(style);
            text.append(piece);
            for (int i = 0; i < piece.length(); i++) owner.add(index);
            return Optional.empty();
        }, Style.EMPTY);
        URI[] linkAt = new URI[text.length()];
        for (URI uri : links) {
            for (String url : shownAs.containsKey(uri) ? List.of(uri.toString(), shownAs.get(uri)) : List.of(uri.toString())) {
                int at = text.indexOf(url);
                while (at >= 0) {
                    boolean free = true;
                    for (int i = at; i < at + url.length(); i++) free &= linkAt[i] == null;
                    if (free) for (int i = at; i < at + url.length(); i++) linkAt[i] = uri;
                    at = text.indexOf(url, at + url.length());
                }
            }
        }
        MutableComponent out = Component.empty();
        StringBuilder run = new StringBuilder();
        int runPiece = -1;
        URI runLink = null;
        for (int i = 0; i <= text.length(); i++) {
            boolean end = i == text.length();
            if (!end && run.length() > 0 && (owner.get(i) != runPiece || linkAt[i] != runLink)) end = true;
            if (end && run.length() > 0) {
                Style style = styles.get(runPiece);
                if (runLink != null) {
                    style = style.withColor(LINK_RGB).withUnderlined(true);
                    if (!(style.getClickEvent() instanceof ClickEvent.OpenUrl)) style = style.withClickEvent(new ClickEvent.OpenUrl(runLink));
                }
                out.append(Component.literal(run.toString()).withStyle(style));
                run.setLength(0);
            }
            if (i == text.length()) break;
            runPiece = owner.get(i);
            runLink = linkAt[i];
            run.append(text.charAt(i));
        }
        return out;
    }

    private static final Pattern IMAGE_PATH = Pattern.compile("(?i).*\\.(png|jpe?g|jfif|gif|bmp)$");
    private static final Pattern IMGUR_POST = Pattern.compile("/[A-Za-z0-9]{5,8}");

    /** Whether the link itself is probably a picture rather than a page. */
    public static boolean looksLikeImage(URI uri) {
        if (!MediaFetcher.isLoadableScheme(uri)) return false;
        String host = uri.getHost().toLowerCase(java.util.Locale.ROOT);
        String path = uri.getPath() == null ? "" : uri.getPath();
        if (IMAGE_PATH.matcher(path).matches()) return true;
        if (host.matches("encrypted-tbn\\d\\.gstatic\\.com")) return true; // Google Images thumbnails
        if ((host.equals("imgur.com") || host.equals("www.imgur.com")) && IMGUR_POST.matcher(path).matches()) return true;
        return host.equals("i.imgur.com") || host.equals("i.redd.it") || host.equals("pbs.twimg.com")
                || host.equals("media.discordapp.net") || host.equals("i.ibb.co") || host.equals("i.postimg.cc");
    }


    /**
     * Pictures of messages decorated without a visible marker. Weak keys: an entry goes when chat
     * drops the message. Keys compare by content, so a message sent twice shares its pictures,
     * which is what the URL-keyed registry does anyway.
     */
    /** By identity: two equal messages are still separate messages. */
    private static final Map<Component, List<MediaRef>> SILENT = new com.google.common.collect.MapMaker().weakKeys().makeMap();

    /** The pictures this message links to, in order. */
    public static List<MediaRef> refsIn(Component message) {
        List<MediaRef> all = allRefsIn(message);
        if (all.isEmpty()) return all;
        List<MediaRef> shown = new ArrayList<>(all.size());
        for (MediaRef ref : all) if (inline(ref)) shown.add(ref);
        return shown;
    }

    /** The pictures this message links to, whether or not the mode shows them in chat. */
    public static List<MediaRef> allRefsIn(Component message) {
        List<MediaRef> silent = SILENT.get(message);
        if (silent != null) return silent;
        List<MediaRef> refs = new ArrayList<>();
        dev.rtmkrptn.modernchat.compat.Mc.visit(message, (style, text) -> {
            MediaRef ref = refFromClick(style.getClickEvent());
            if (ref != null && !refs.contains(ref)) refs.add(ref);
            return Optional.empty();
        }, Style.EMPTY);
        return refs;
    }

    public static MediaRef refFromClick(ClickEvent event) {
        if (!(event instanceof ClickEvent.Custom(Identifier id, Optional<Tag> payload)) || !CLICK_ID.equals(id)) {
            return null;
        }
        try {
            return payload.flatMap(Tag::asString).map(Integer::parseInt).map(MediaRegistry::get).orElse(null);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static boolean alreadyDecorated(Component message) {
        return !allRefsIn(message).isEmpty();
    }

    /**
     * The message as it should be laid out: links whose picture stands in for them are cut out,
     * together with the space before them. Returns the same instance when nothing changes.
     */
    public static Component withoutReplacedLinks(Component message) {
        return withoutReplacedLinks(message, refsIn(message));
    }

    /** As above, for text derived from a message whose pictures are {@code refs}. */
    public static Component withoutReplacedLinks(Component message, List<MediaRef> refs) {
        if (refs.isEmpty()) return message;
        Set<String> cut = new HashSet<>();
        for (MediaRef ref : refs) if (ref.replacesLinkText()) cut.add(ref.uri.toString());
        if (cut.isEmpty()) return message;

        // Flatten to styled pieces; links made clickable by the server go as a whole piece.
        List<Style> styles = new ArrayList<>();
        StringBuilder text = new StringBuilder();
        List<Integer> owner = new ArrayList<>(); // piece index for each char
        List<Boolean> drops = new ArrayList<>();
        dev.rtmkrptn.modernchat.compat.Mc.visit(message, (style, piece) -> {
            int index = styles.size();
            styles.add(style);
            drops.add(style.getClickEvent() instanceof ClickEvent.OpenUrl(URI uri) && cut.contains(uri.toString()));
            text.append(piece);
            for (int i = 0; i < piece.length(); i++) owner.add(index);
            return Optional.empty();
        }, Style.EMPTY);

        boolean[] remove = new boolean[text.length()];
        for (int i = 0; i < remove.length; i++) remove[i] = drops.get(owner.get(i));
        for (String url : cut) {
            int at = text.indexOf(url);
            while (at >= 0) {
                for (int i = at; i < at + url.length(); i++) remove[i] = true;
                at = text.indexOf(url, at + url.length());
            }
        }
        // Take the space in front of each cut-out link with it.
        for (int i = 0; i + 1 < remove.length; i++) {
            if (!remove[i] && remove[i + 1] && text.charAt(i) == ' ') remove[i] = true;
        }

        MutableComponent out = Component.empty();
        StringBuilder run = new StringBuilder();
        int runPiece = -1;
        for (int i = 0; i < remove.length; i++) {
            if (remove[i]) continue;
            int piece = owner.get(i);
            if (piece != runPiece && run.length() > 0) {
                out.append(Component.literal(run.toString()).withStyle(styles.get(runPiece)));
                run.setLength(0);
            }
            runPiece = piece;
            run.append(text.charAt(i));
        }
        if (run.length() > 0) out.append(Component.literal(run.toString()).withStyle(styles.get(runPiece)));
        return out;
    }

    /** The place held for loading media whose size is not known yet. */
    private static final int UNKNOWN_WIDTH = 64, UNKNOWN_HEIGHT = 48;

    /**
     * Appends spacer lines for each visible image in the message. {@code maxWidth} is the chat's
     * text width; images wider than it are shrunk to fit.
     */
    public static List<FormattedCharSequence> withSpacers(Component message, List<FormattedCharSequence> lines, int maxWidth, int x) {
        List<MediaRef> refs = refsIn(message);
        if (refs.isEmpty()) return lines;
        List<FormattedCharSequence> out = null;
        Minecraft mc = Minecraft.getInstance();
        int bandHeight = ModernChatClient.chatEntryHeight(mc);
        for (MediaRef ref : refs) {
            // While a picture loads its link is already hidden: a placeholder holds its place.
            boolean loading = ref.state() == MediaRef.State.LOADING && ref.replacesLinkText();
            if (!ref.occupiesSpace() && !loading) continue;
            if (out == null) {
                // A line left empty by the hidden link (a message that is only a picture) would
                // sit as a blank row above it: the picture takes its place instead.
                out = new ArrayList<>(lines);
                out.removeIf(MediaLinks::blank);
            }
            if (!loading && dev.rtmkrptn.modernchat.render.LinkCard.isCard(ref)) {
                // A web page: its preview card, under the link.
                int room = maxWidth > 0 ? maxWidth : dev.rtmkrptn.modernchat.render.LinkCard.MAX_W;
                dev.rtmkrptn.modernchat.render.LinkCard.Layout card = dev.rtmkrptn.modernchat.render.LinkCard.layout(ref, room);
                int cardBands = (card.height() + bandHeight - 1) / bandHeight;
                Style cardLink = linkStyle(ref);
                for (int i = 0; i < cardBands; i++) {
                    out.add(new MediaSpacer(ref, i, x, card.width(), card.height(), cardLink, true, room));
                }
                continue;
            }
            // Loading: the size it will have when that is known already, else a guess.
            boolean sized = ref.displayWidth() > 0 && ref.displayHeight() > 0;
            int w = loading && !sized ? UNKNOWN_WIDTH : ref.displayWidth();
            int h = loading && !sized ? UNKNOWN_HEIGHT : ref.displayHeight();
            if (maxWidth > 0 && w > maxWidth) {
                h = Math.max(1, Math.round(h * (maxWidth / (float) w)));
                w = maxWidth;
            }
            int bands = (h + bandHeight - 1) / bandHeight;
            Style link = linkStyle(ref);
            for (int i = 0; i < bands; i++) out.add(new MediaSpacer(ref, i, x, w, h, link, false, maxWidth));
        }
        return out == null ? lines : out;
    }

    /**
     * Whether a message's {@code body} (its words, without the sender's name) is nothing but one
     * picture or video: its link gives way to it (it has loaded or is loading) and no words are
     * left around it. A web page's card is not a picture.
     */
    public static boolean alone(Component message, Component body) {
        List<MediaRef> refs = refsIn(message);
        if (refs.size() != 1) return false;
        MediaRef ref = refs.get(0);
        if (!ref.replacesLinkText() || ref.fromPage()) return false;
        return withoutReplacedLinks(body, refs).getString().isBlank();
    }

    /** Whether the message links media that its mod shows bare (ChatMediaSources.Source#bare). */
    public static boolean bare(Component message) {
        return dev.rtmkrptn.modernchat.compat.Mc.visit(message, (style, piece) -> {
            if (style.getClickEvent() instanceof ClickEvent.OpenUrl(URI uri)) {
                var source = dev.rtmkrptn.modernchat.api.ChatMediaSources.get(uri);
                if (source != null && source.bare(uri)) return Optional.of(Boolean.TRUE);
            }
            return Optional.<Boolean>empty();
        }, Style.EMPTY).isPresent();
    }

    private static boolean blank(FormattedCharSequence line) {
        boolean[] seen = {false};
        line.accept((index, style, codePoint) -> {
            if (Character.isWhitespace(codePoint)) return true;
            seen[0] = true;
            return false;
        });
        return !seen[0];
    }

    /** Clicking the picture opens the link, through vanilla's usual "open this link?" screen. */
    private static Style linkStyle(MediaRef ref) {
        if (ref.external != null) {
            Component hover = ref.external.hover(ref.uri);
            Style style = Style.EMPTY.withClickEvent(new ClickEvent.OpenUrl(ref.uri));
            return hover == null ? style : style.withHoverEvent(new HoverEvent.ShowText(hover));
        }
        return Style.EMPTY
                .withClickEvent(new ClickEvent.OpenUrl(ref.uri))
                .withHoverEvent(new HoverEvent.ShowText(dev.rtmkrptn.modernchat.Lang.c("media.open_link")
                        .append(Component.literal("\n" + ref.uri).withStyle(ChatFormatting.GRAY))));
    }

    private static URI parse(String s) {
        try {
            URI uri = new URI(s);
            return uri.getHost() == null ? null : uri;
        } catch (Exception e) {
            return null;
        }
    }

    private static String trimTrailingPunctuation(String s) {
        int end = s.length();
        while (end > 0 && ".,;:!?)]}".indexOf(s.charAt(end - 1)) >= 0) end--;
        return s.substring(0, end);
    }
}
