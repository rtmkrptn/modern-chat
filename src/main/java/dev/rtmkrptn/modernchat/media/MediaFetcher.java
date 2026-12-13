package dev.rtmkrptn.modernchat.media;

import dev.rtmkrptn.modernchat.config.ModernChatConfig;
import org.jspecify.annotations.Nullable;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;
import java.util.OptionalLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Downloads an image for a chat link, from any HTTPS site.
 *
 * <p>A link straight to a picture is used as is. A link to a web page (an imgur post, a news
 * article) is read just far enough to find the picture the page itself names for previews
 * ({@code og:image} / {@code twitter:image}), and that is fetched instead.
 *
 * <p>Safety: HTTPS only; addresses on your own machine or home network are refused (so a chat
 * link can't make your game poke your router); every redirect hop is checked again; a hard byte
 * cap is enforced while streaming; and the format is decided by the file's first bytes, never by
 * its name or Content-Type.
 */
public final class MediaFetcher {
    private static final int MAX_REDIRECTS = 4;
    /** Pages are read only up to the end of their head, where preview tags live, and never past this. */
    private static final int MAX_PAGE_BYTES = 3 * 1024 * 1024;

    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NEVER) // redirects are followed by hand, below
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    public enum Format { PNG, JPEG, GIF, BMP }

    /**
     * What a link gave: a picture, or a web page's preview (its picture, if it names one, and
     * its title, site and description).
     *
     * @param fromPage true when the link is a web page rather than the picture itself
     */
    public record Fetched(byte @Nullable [] bytes, @Nullable Format format, boolean fromPage, @Nullable PageInfo page) {
    }

    /** A web page's preview text; any part may be missing. */
    public record PageInfo(@Nullable String site, @Nullable String title, @Nullable String description) {
        boolean isEmpty() {
            return title == null && description == null;
        }
    }

    /** Whether web page previews may be fetched at all. */
    public static boolean pagesAllowed() {
        return !"off".equals(ModernChatConfig.get().webPreviewMode);
    }

    public static final class FetchException extends IOException {
        public FetchException(String message) {
            super(message);
        }
    }

    private MediaFetcher() {
    }

    /** HTTPS with no credentials in the URL: the only links Modern Chat will ever load. */
    public static boolean isLoadableScheme(@Nullable URI uri) {
        return uri != null && uri.getHost() != null
                && "https".equalsIgnoreCase(uri.getScheme())
                && uri.getUserInfo() == null;
    }

    /** Blocking; call from a worker thread. */
    /** Told a picture's size in pixels as soon as its first bytes say it, on the fetching thread. */
    public interface SizeListener {
        void size(int width, int height);
    }

    private static final SizeListener NOT_ASKED = (w, h) -> {
    };

    public static Fetched fetch(URI uri) throws IOException, InterruptedException {
        return fetch(uri, NOT_ASKED);
    }

    /** @param onSize told the size of a linked picture early; not of a page's preview picture */
    public static Fetched fetch(URI uri, SizeListener onSize) throws IOException, InterruptedException {
        URI video = youTubeThumbnail(uri, "maxresdefault");
        if (video != null) return fetchYouTube(uri, video);
        URI direct = rewriteKnownPages(uri);
        Response first = get(direct, pagesAllowed(), onSize);
        if (first.image != null) return new Fetched(first.bytes, first.image, false, null);

        // A web page: its preview text, and the picture it advertises for link previews.
        PageInfo info = first.info;
        URI preview = first.previewImage;
        if (preview != null) {
            try {
                Response second = get(preview, false, NOT_ASKED);
                if (second.image != null) return new Fetched(second.bytes, second.image, true, info);
            } catch (FetchException e) {
                if (info == null || info.isEmpty()) throw e;
            }
        }
        if (info == null || info.isEmpty()) throw new FetchException(dev.rtmkrptn.modernchat.Lang.t("media.no_preview"));
        return new Fetched(null, null, true, info); // a text-only card
    }

    /**
     * A YouTube video: its thumbnail and title, without loading YouTube's 1.5 MB page. The title
     * comes from YouTube's oEmbed answer, a few hundred bytes of JSON.
     */
    private static Fetched fetchYouTube(URI link, URI thumbnail) throws IOException, InterruptedException {
        if (!pagesAllowed()) throw new FetchException(dev.rtmkrptn.modernchat.Lang.t("media.not_image"));
        PageInfo info = new PageInfo("YouTube", null, null);
        try {
            URI oembed = URI.create("https://www.youtube.com/oembed?format=json&url="
                    + java.net.URLEncoder.encode(link.toString(), StandardCharsets.UTF_8));
            Response json = getText(oembed);
            com.google.gson.JsonObject o = com.google.gson.JsonParser.parseString(new String(json.bytes, StandardCharsets.UTF_8)).getAsJsonObject();
            String title = o.has("title") ? o.get("title").getAsString() : null;
            String author = o.has("author_name") ? o.get("author_name").getAsString() : null;
            info = new PageInfo("YouTube", clean(title), clean(author));
        } catch (Exception e) {
            // No title then; the thumbnail alone still makes a card.
        }
        // Not every video has the full-size thumbnail; the 320x180 one always exists (and,
        // unlike the sizes in between, has no black bars).
        Response thumb;
        try {
            thumb = get(thumbnail, false, NOT_ASKED);
        } catch (FetchException e) {
            thumb = get(youTubeThumbnail(link, "mqdefault"), false, NOT_ASKED);
        }
        return new Fetched(thumb.bytes, thumb.image, true, info);
    }

    private static final Pattern IMGUR_POST = Pattern.compile("/([A-Za-z0-9]{5,8})");
    private static final Pattern YOUTUBE_PATH = Pattern.compile("/(?:shorts|embed|live|v)/([A-Za-z0-9_-]{11})(?:[/?#].*)?");
    private static final Pattern YOUTUBE_SHORT = Pattern.compile("/([A-Za-z0-9_-]{11})/?");
    private static final Pattern YOUTUBE_V = Pattern.compile("(?:^|&)v=([A-Za-z0-9_-]{11})(?:&|$)");

    /**
     * The thumbnail of a YouTube video link (watch, youtu.be, shorts, embed, live), or null if
     * the link is not one. {@code size} is YouTube's thumbnail name, such as maxresdefault.
     */
    static @Nullable URI youTubeThumbnail(URI uri, String size) {
        String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
        String path = uri.getRawPath() == null ? "" : uri.getRawPath();
        String id = null;
        if (host.equals("youtu.be")) {
            Matcher m = YOUTUBE_SHORT.matcher(path);
            if (m.matches()) id = m.group(1);
        } else if (host.equals("youtube.com") || host.endsWith(".youtube.com")
                || host.equals("youtube-nocookie.com") || host.endsWith(".youtube-nocookie.com")) {
            Matcher m = YOUTUBE_PATH.matcher(path);
            if (m.matches()) {
                id = m.group(1);
            } else if (path.equals("/watch") && uri.getRawQuery() != null) {
                Matcher q = YOUTUBE_V.matcher(uri.getRawQuery());
                if (q.find()) id = q.group(1);
            }
        }
        return id == null ? null : URI.create("https://i.ytimg.com/vi/" + id + "/" + size + ".jpg");
    }

    /** imgur.com/AbCdEf is a page around a single picture whose direct address is known. */
    private static URI rewriteKnownPages(URI uri) {
        String host = uri.getHost().toLowerCase(Locale.ROOT);
        if ((host.equals("imgur.com") || host.equals("www.imgur.com")) && uri.getPath() != null) {
            Matcher m = IMGUR_POST.matcher(uri.getPath());
            if (m.matches()) return URI.create("https://i.imgur.com/" + m.group(1) + ".png");
        }
        return uri;
    }

    private record Response(byte[] bytes, @Nullable Format image, @Nullable URI previewImage, @Nullable PageInfo info) {
    }

    /** A small JSON or text answer (oEmbed), capped at 64 KB. */
    private static Response getText(URI uri) throws IOException, InterruptedException {
        checkSafe(uri);
        HttpRequest request = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofSeconds(10))
                .header("User-Agent", "Mozilla/5.0 (compatible; ModernChat/1.0; Minecraft chat mod)")
                .GET()
                .build();
        HttpResponse<InputStream> response = CLIENT.send(request, HttpResponse.BodyHandlers.ofInputStream());
        try (InputStream body = response.body()) {
            if (response.statusCode() != 200) throw new FetchException(dev.rtmkrptn.modernchat.Lang.t("media.http_status", response.statusCode()));
            return new Response(readCapped(body, 64 * 1024, false, NOT_ASKED), null, null, null);
        }
    }

    private static Response get(URI uri, boolean allowPage, SizeListener onSize) throws IOException, InterruptedException {
        ModernChatConfig config = ModernChatConfig.get();
        URI current = uri;
        for (int hop = 0; hop <= MAX_REDIRECTS; hop++) {
            checkSafe(current);
            HttpRequest request = HttpRequest.newBuilder(current)
                    .timeout(Duration.ofSeconds(15))
                    .header("User-Agent", "Mozilla/5.0 (compatible; ModernChat/1.0; Minecraft chat mod)")
                    .header("Accept", "image/png,image/jpeg,image/gif,image/bmp,text/html;q=0.8,*/*;q=0.1")
                    .GET()
                    .build();
            HttpResponse<InputStream> response = CLIENT.send(request, HttpResponse.BodyHandlers.ofInputStream());
            int status = response.statusCode();
            if (status >= 300 && status < 400) {
                response.body().close();
                String location = response.headers().firstValue("Location")
                        .orElseThrow(() -> new FetchException("redirect without a location"));
                current = current.resolve(location.trim().replace(" ", "%20"));
                continue;
            }
            try (InputStream body = response.body()) {
                if (status != 200) throw new FetchException(dev.rtmkrptn.modernchat.Lang.t("media.http_status", status));
                String type = response.headers().firstValue("Content-Type").orElse("").toLowerCase(Locale.ROOT);
                if (type.startsWith("text/html") || type.startsWith("application/xhtml")) {
                    if (!allowPage) throw new FetchException(dev.rtmkrptn.modernchat.Lang.t("media.not_image"));
                    byte[] page = readHead(body);
                    return new Response(page, null, previewImageOf(page, current), pageInfoOf(page, current));
                }
                OptionalLong declared = response.headers().firstValueAsLong("Content-Length");
                if (declared.isPresent() && declared.getAsLong() > config.maxDownloadBytes) {
                    throw new FetchException(dev.rtmkrptn.modernchat.Lang.t("media.too_big", humanBytes(config.maxDownloadBytes)));
                }
                byte[] bytes = readCapped(body, config.maxDownloadBytes, true, onSize);
                Format format = sniff(bytes);
                if (format == null) throw new FetchException(dev.rtmkrptn.modernchat.Lang.t("media.bad_format"));
                return new Response(bytes, format, null, null);
            }
        }
        throw new FetchException(dev.rtmkrptn.modernchat.Lang.t("media.redirects"));
    }

    /** Refuses anything that isn't HTTPS to a public internet address. */
    private static void checkSafe(URI uri) throws FetchException {
        if (!isLoadableScheme(uri)) throw new FetchException(dev.rtmkrptn.modernchat.Lang.t("media.https_only"));
        InetAddress[] addresses;
        try {
            addresses = InetAddress.getAllByName(uri.getHost());
        } catch (UnknownHostException e) {
            throw new FetchException(dev.rtmkrptn.modernchat.Lang.t("media.unknown_site", uri.getHost()));
        }
        for (InetAddress a : addresses) {
            if (isPrivate(a)) throw new FetchException(uri.getHost() + " is a local or private network address");
        }
    }

    static boolean isPrivate(InetAddress a) {
        if (a.isAnyLocalAddress() || a.isLoopbackAddress() || a.isLinkLocalAddress()
                || a.isSiteLocalAddress() || a.isMulticastAddress()) return true;
        byte[] b = a.getAddress();
        if (a instanceof Inet6Address) return (b[0] & 0xFE) == 0xFC; // fc00::/7 unique local
        int first = b[0] & 0xFF;
        int second = b[1] & 0xFF;
        return first == 0 || (first == 100 && second >= 64 && second < 128); // 0/8, CGNAT 100.64/10
    }

    private static final Pattern META = Pattern.compile("<meta\\b[^>]*>", Pattern.CASE_INSENSITIVE);
    private static final Pattern ATTR = Pattern.compile("([a-zA-Z:_-]+)\\s*=\\s*(\"([^\"]*)\"|'([^']*)')");

    /** The page's og:image (or twitter:image), resolved against the page address. */
    static @Nullable URI previewImageOf(byte[] page, URI base) {
        String html = new String(page, StandardCharsets.UTF_8);
        String og = null;
        String twitter = null;
        Matcher meta = META.matcher(html);
        while (meta.find()) {
            String key = null;
            String content = null;
            Matcher attr = ATTR.matcher(meta.group());
            while (attr.find()) {
                String name = attr.group(1).toLowerCase(Locale.ROOT);
                String value = attr.group(3) != null ? attr.group(3) : attr.group(4);
                if (name.equals("property") || name.equals("name")) key = value.toLowerCase(Locale.ROOT);
                else if (name.equals("content")) content = value;
            }
            if (key == null || content == null || content.isBlank()) continue;
            if (og == null && (key.equals("og:image") || key.equals("og:image:url") || key.equals("og:image:secure_url"))) og = content;
            if (twitter == null && (key.equals("twitter:image") || key.equals("twitter:image:src"))) twitter = content;
        }
        String found = og != null ? og : twitter;
        if (found == null) return null;
        try {
            URI uri = base.resolve(found.trim().replace("&amp;", "&").replace(" ", "%20"));
            return isLoadableScheme(uri) ? uri : null;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static final byte[] HEAD_END = "</head>".getBytes(StandardCharsets.US_ASCII);

    /**
     * A page up to the end of its head, where the preview tags are: big pages (YouTube's is
     * 1.5 MB, its og:image some 900 KB in) are not read further than needed.
     */
    private static byte[] readHead(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream(256 * 1024);
        byte[] buf = new byte[16 * 1024];
        int matched = 0; // how much of "</head>" the bytes so far end with
        int n;
        while (out.size() < MAX_PAGE_BYTES && (n = in.read(buf, 0, Math.min(buf.length, MAX_PAGE_BYTES - out.size()))) != -1) {
            out.write(buf, 0, n);
            for (int i = 0; i < n; i++) {
                int c = Character.toLowerCase(buf[i]);
                matched = c == HEAD_END[matched] ? matched + 1 : (c == HEAD_END[0] ? 1 : 0);
                if (matched == HEAD_END.length) return out.toByteArray();
            }
        }
        return out.toByteArray();
    }

    private static final Pattern TITLE = Pattern.compile("<title[^>]*>([^<]*)</title>", Pattern.CASE_INSENSITIVE);

    /** The page's preview text: og:/twitter: tags, then the plain title and description. */
    static @Nullable PageInfo pageInfoOf(byte[] page, URI base) {
        String html = new String(page, StandardCharsets.UTF_8);
        java.util.Map<String, String> tags = new java.util.HashMap<>();
        Matcher meta = META.matcher(html);
        while (meta.find()) {
            String key = null;
            String content = null;
            Matcher attr = ATTR.matcher(meta.group());
            while (attr.find()) {
                String name = attr.group(1).toLowerCase(Locale.ROOT);
                String value = attr.group(3) != null ? attr.group(3) : attr.group(4);
                if (name.equals("property") || name.equals("name")) key = value.toLowerCase(Locale.ROOT);
                else if (name.equals("content")) content = value;
            }
            if (key != null && content != null && !content.isBlank()) tags.putIfAbsent(key, content);
        }
        String title = first(tags, "og:title", "twitter:title");
        if (title == null) {
            Matcher t = TITLE.matcher(html);
            if (t.find()) title = t.group(1);
        }
        String description = first(tags, "og:description", "twitter:description", "description");
        String site = first(tags, "og:site_name", "application-name");
        if (site == null && base.getHost() != null) site = base.getHost().replaceFirst("^www\\.", "");
        PageInfo info = new PageInfo(clean(site), clean(title), clean(description));
        return info.isEmpty() ? null : info;
    }

    private static @Nullable String first(java.util.Map<String, String> tags, String... keys) {
        for (String k : keys) {
            String v = tags.get(k);
            if (v != null) return v;
        }
        return null;
    }

    private static final Pattern ENTITY = Pattern.compile("&(#x[0-9a-fA-F]+|#[0-9]+|amp|lt|gt|quot|apos|nbsp|laquo|raquo|mdash|ndash|hellip);");

    /** Decodes HTML entities, folds whitespace, drops control and formatting codes; null if blank. */
    static @Nullable String clean(@Nullable String s) {
        if (s == null) return null;
        Matcher m = ENTITY.matcher(s);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            String e = m.group(1);
            String r = switch (e) {
                case "amp" -> "&";
                case "lt" -> "<";
                case "gt" -> ">";
                case "quot" -> "\"";
                case "apos" -> "'";
                case "nbsp" -> " ";
                case "laquo" -> "«";
                case "raquo" -> "»";
                case "mdash" -> "—";
                case "ndash" -> "–";
                case "hellip" -> "…";
                default -> {
                    try {
                        int cp = e.startsWith("#x") ? Integer.parseInt(e.substring(2), 16) : Integer.parseInt(e.substring(1));
                        yield Character.isValidCodePoint(cp) ? Character.toString(cp) : "";
                    } catch (NumberFormatException ex) {
                        yield "";
                    }
                }
            };
            m.appendReplacement(out, Matcher.quoteReplacement(r));
        }
        m.appendTail(out);
        String text = out.toString().replace('\u00a7', ' ').replaceAll("[\\p{Cntrl}\\s]+", " ").strip();
        if (text.length() > 300) text = text.substring(0, 300);
        return text.isEmpty() ? null : text;
    }

    /** @param strict throw past the cap (images); otherwise just stop reading (pages). */
    private static byte[] readCapped(InputStream in, int cap, boolean strict, SizeListener onSize) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream(Math.min(cap, 256 * 1024));
        byte[] buf = new byte[16 * 1024];
        int total = 0;
        int n;
        boolean sizeKnown = onSize == NOT_ASKED;
        while ((n = in.read(buf)) != -1) {
            if (total + n > cap) {
                if (strict) throw new FetchException(dev.rtmkrptn.modernchat.Lang.t("media.too_big", humanBytes(cap)));
                out.write(buf, 0, cap - total);
                break;
            }
            total += n;
            out.write(buf, 0, n);
            if (!sizeKnown && total <= SIZE_IN_FIRST_BYTES) {
                int[] size = pixelSize(out.toByteArray());
                if (size != null) {
                    sizeKnown = true;
                    onSize.size(size[0], size[1]);
                }
            }
        }
        return out.toByteArray();
    }

    /** How far into a picture its size is looked for: a JPEG's may follow its EXIF block. */
    private static final int SIZE_IN_FIRST_BYTES = 64 * 1024;

    /**
     * A picture's width and height in pixels, read from its first bytes, or null while they do
     * not say it yet (or for a format that is not a picture).
     */
    public static int @Nullable [] pixelSize(byte[] b) {
        Format format = sniff(b);
        if (format == null) return null;
        int w, h;
        switch (format) {
            case PNG -> {
                if (b.length < 24) return null;
                w = bigEndian32(b, 16);
                h = bigEndian32(b, 20);
            }
            case GIF -> {
                if (b.length < 10) return null;
                w = littleEndian16(b, 6);
                h = littleEndian16(b, 8);
            }
            case BMP -> {
                if (b.length < 26) return null;
                w = littleEndian32(b, 18);
                h = Math.abs(littleEndian32(b, 22)); // negative: stored top down
            }
            case JPEG -> {
                int[] size = jpegSize(b);
                if (size == null) return null;
                w = size[0];
                h = size[1];
            }
            default -> {
                return null;
            }
        }
        return w > 0 && h > 0 ? new int[] {w, h} : null;
    }

    /** Walks a JPEG's segments to its frame header (SOF), which holds the size. */
    private static int @Nullable [] jpegSize(byte[] b) {
        int i = 2;
        while (i + 9 < b.length) {
            if ((b[i] & 0xFF) != 0xFF) return null;
            int marker = b[i + 1] & 0xFF;
            if (marker == 0xFF) {
                i++; // padding
                continue;
            }
            boolean standalone = marker == 0x01 || (marker >= 0xD0 && marker <= 0xD8);
            if (standalone) {
                i += 2;
                continue;
            }
            // Frame headers are C0 to CF, except C4 (Huffman tables), C8 (reserved) and CC (arithmetic coding).
            if (marker >= 0xC0 && marker <= 0xCF && marker != 0xC4 && marker != 0xC8 && marker != 0xCC) {
                return new int[] {bigEndian16(b, i + 7), bigEndian16(b, i + 5)};
            }
            i += 2 + bigEndian16(b, i + 2);
        }
        return null;
    }

    private static int bigEndian16(byte[] b, int at) {
        return (b[at] & 0xFF) << 8 | (b[at + 1] & 0xFF);
    }

    private static int bigEndian32(byte[] b, int at) {
        return bigEndian16(b, at) << 16 | bigEndian16(b, at + 2);
    }

    private static int littleEndian16(byte[] b, int at) {
        return (b[at] & 0xFF) | (b[at + 1] & 0xFF) << 8;
    }

    private static int littleEndian32(byte[] b, int at) {
        return littleEndian16(b, at) | littleEndian16(b, at + 2) << 16;
    }

    public static @Nullable Format sniff(byte[] b) {
        if (b.length >= 8 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') return Format.PNG;
        if (b.length >= 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) return Format.JPEG;
        if (b.length >= 6 && b[0] == 'G' && b[1] == 'I' && b[2] == 'F' && b[3] == '8') return Format.GIF;
        if (b.length >= 2 && b[0] == 'B' && b[1] == 'M') return Format.BMP;
        return null;
    }

    static String humanBytes(long bytes) {
        if (bytes >= 1024 * 1024) return String.format(Locale.ROOT, "%.1f MB", bytes / (1024.0 * 1024.0));
        return (bytes / 1024) + " KB";
    }
}
