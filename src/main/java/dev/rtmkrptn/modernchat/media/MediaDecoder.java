package dev.rtmkrptn.modernchat.media;

import dev.rtmkrptn.modernchat.config.ModernChatConfig;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;

import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.stream.ImageInputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;

/**
 * Turns downloaded bytes into display-sized ARGB frames, entirely in Java.
 *
 * <p>Only pixels survive decoding: EXIF and every other metadata block are dropped. Sizes are
 * read from the header and checked before any pixel data is decoded. Nothing here touches AWT's
 * windowing toolkit; {@code BufferedImage#getRGB} is plain array work.
 *
 * <p>GIFs are composited frame by frame, honouring each frame's offset and its disposal method
 * ({@code none}, {@code doNotDispose}, {@code restoreToBackgroundColor}, {@code restoreToPrevious}),
 * because most real GIFs store only the changed rectangle of each frame.
 */
public final class MediaDecoder {
    private static final String GIF_IMAGE_FORMAT = "javax_imageio_gif_image_1.0";
    private static final String GIF_STREAM_FORMAT = "javax_imageio_gif_stream_1.0";

    /**
     * @param frameWidth  texture pixels per frame = displayWidth * scale
     * @param delaysMs    one per frame; a single-frame image has one entry
     */
    public record Decoded(int displayWidth, int displayHeight, int scale,
                          int frameWidth, int frameHeight, List<int[]> frames, int[] delaysMs) {
        public boolean animated() {
            return frames.size() > 1;
        }
    }

    private MediaDecoder() {
    }

    public static Decoded decode(byte[] bytes, MediaFetcher.Format format) throws IOException {
        return format == MediaFetcher.Format.GIF ? decodeGif(bytes) : decodeStill(bytes, format);
    }

    // ---- still images ----------------------------------------------------------------------

    private static Decoded decodeStill(byte[] bytes, MediaFetcher.Format format) throws IOException {
        ModernChatConfig config = ModernChatConfig.get();
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            ImageReader reader = readerFor(in, format.name().toLowerCase());
            try {
                reader.setInput(in, true, true); // ignoreMetadata: EXIF is never even parsed
                int w = reader.getWidth(0);
                int h = reader.getHeight(0);
                checkSourceSize(w, h, config);

                Size size = displaySize(w, h, config, false, 1);
                // Let the codec skip rows/columns we would throw away anyway.
                ImageReadParam param = reader.getDefaultReadParam();
                int sub = Math.max(1, Math.min(w / size.frameW, h / size.frameH));
                if (sub > 1) param.setSourceSubsampling(sub, sub, 0, 0);
                BufferedImage img = reader.read(0, param);

                int[] argb = img.getRGB(0, 0, img.getWidth(), img.getHeight(), null, 0, img.getWidth());
                int[] frame = boxResize(argb, img.getWidth(), img.getHeight(), size.frameW, size.frameH);
                return new Decoded(size.displayW, size.displayH, size.scale, size.frameW, size.frameH,
                        List.of(frame), new int[]{0});
            } finally {
                reader.dispose();
            }
        }
    }

    // ---- GIF --------------------------------------------------------------------------------

    private static Decoded decodeGif(byte[] bytes) throws IOException {
        ModernChatConfig config = ModernChatConfig.get();
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            ImageReader reader = readerFor(in, "gif");
            try {
                reader.setInput(in, false, false); // GIF timing/disposal lives in metadata

                int canvasW = 0;
                int canvasH = 0;
                IIOMetadata streamMeta = reader.getStreamMetadata();
                if (streamMeta != null) {
                    Node lsd = child(streamMeta.getAsTree(GIF_STREAM_FORMAT), "LogicalScreenDescriptor");
                    if (lsd != null) {
                        canvasW = intAttr(lsd, "logicalScreenWidth", 0);
                        canvasH = intAttr(lsd, "logicalScreenHeight", 0);
                    }
                }
                if (canvasW <= 0 || canvasH <= 0) {
                    canvasW = reader.getWidth(0);
                    canvasH = reader.getHeight(0);
                }
                checkSourceSize(canvasW, canvasH, config);

                int frameBudget = (int) Math.min(config.maxGifFrames,
                        Math.max(1, config.maxGifTotalPixels / ((long) canvasW * canvasH)));

                Size size = displaySize(canvasW, canvasH, config, true, frameBudget);
                int[] canvas = new int[canvasW * canvasH];
                List<int[]> frames = new ArrayList<>();
                List<Integer> delays = new ArrayList<>();

                for (int i = 0; i < frameBudget; i++) {
                    BufferedImage img;
                    IIOMetadata meta;
                    try {
                        img = reader.read(i);
                        meta = reader.getImageMetadata(i);
                    } catch (IndexOutOfBoundsException end) {
                        break;
                    }

                    int left = 0, top = 0, delayCs = 0;
                    String disposal = "none";
                    Node root = meta.getAsTree(GIF_IMAGE_FORMAT);
                    Node desc = child(root, "ImageDescriptor");
                    if (desc != null) {
                        left = intAttr(desc, "imageLeftPosition", 0);
                        top = intAttr(desc, "imageTopPosition", 0);
                    }
                    Node gce = child(root, "GraphicControlExtension");
                    if (gce != null) {
                        delayCs = intAttr(gce, "delayTime", 0);
                        disposal = strAttr(gce, "disposalMethod", "none");
                    }

                    int[] previous = "restoreToPrevious".equals(disposal) ? canvas.clone() : null;

                    // Draw this frame's rectangle onto the canvas. GIF transparency is binary.
                    int fw = img.getWidth();
                    int fh = img.getHeight();
                    int[] px = img.getRGB(0, 0, fw, fh, null, 0, fw);
                    for (int y = 0; y < fh; y++) {
                        int cy = top + y;
                        if (cy < 0 || cy >= canvasH) continue;
                        for (int x = 0; x < fw; x++) {
                            int cx = left + x;
                            if (cx < 0 || cx >= canvasW) continue;
                            int p = px[y * fw + x];
                            if ((p >>> 24) != 0) canvas[cy * canvasW + cx] = p;
                        }
                    }

                    frames.add(boxResize(canvas, canvasW, canvasH, size.frameW, size.frameH));
                    // Browsers treat 0-1 cs as "as fast as possible" and clamp to 100 ms; match them.
                    delays.add(delayCs <= 1 ? 100 : delayCs * 10);

                    // Dispose before the next frame.
                    if ("restoreToBackgroundColor".equals(disposal)) {
                        for (int y = Math.max(0, top); y < Math.min(canvasH, top + fh); y++) {
                            Arrays.fill(canvas, y * canvasW + Math.max(0, left),
                                    y * canvasW + Math.min(canvasW, left + fw), 0);
                        }
                    } else if (previous != null) {
                        canvas = previous;
                    }
                }
                if (frames.isEmpty()) throw new IOException(dev.rtmkrptn.modernchat.Lang.t("media.no_frames"));

                int[] delayArray = delays.stream().mapToInt(Integer::intValue).toArray();
                return new Decoded(size.displayW, size.displayH, size.scale, size.frameW, size.frameH,
                        frames, delayArray);
            } finally {
                reader.dispose();
            }
        }
    }

    // ---- helpers ----------------------------------------------------------------------------

    private record Size(int displayW, int displayH, int scale, int frameW, int frameH) {
    }

    /** Most texture memory one GIF may take at a higher quality; past it, its texture gets smaller. */
    private static final long GIF_BYTES_MAX = 48L * 1024 * 1024;

    /**
     * Fits the source into the configured box without upscaling, and picks how many texture
     * pixels each chat pixel gets from the quality setting (see ModernChatConfig.mediaQuality):
     * never more than the source has, and for a GIF never more than fits its texture atlas and
     * memory cap with every frame.
     */
    private static Size displaySize(int w, int h, ModernChatConfig config, boolean animated, int frames) {
        InChat fitted = inChat(w, h);
        int dw = fitted.width(), dh = fitted.height();
        int screen = Math.clamp(screenScale(), 1, 4);
        int want = switch (config.mediaQuality == null ? "normal" : config.mediaQuality) {
            case "low" -> 1;
            case "high" -> animated ? Math.min(2, screen) : screen;
            case "best" -> screen;
            default -> animated ? 1 : 2;
        };
        int scale = Math.max(1, Math.min(want, Math.min(w / dw, h / dh)));
        if (animated) {
            while (scale > 1 && !gifFits(dw * scale, dh * scale, frames)) scale--;
        }
        return new Size(dw, dh, scale, dw * scale, dh * scale);
    }

    /** A picture's size in chat, in GUI units. */
    public record InChat(int width, int height) {
    }

    /** The size in chat of a picture {@code w} by {@code h} pixels: fitted into the box, never enlarged. */
    public static InChat inChat(int w, int h) {
        ModernChatConfig config = ModernChatConfig.get();
        double f = Math.min(1.0, Math.min(config.maxImageWidth / (double) w, config.maxImageHeight / (double) h));
        return new InChat(Math.max(1, (int) Math.round(w * f)), Math.max(1, (int) Math.round(h * f)));
    }

    private static boolean gifFits(int fw, int fh, int frames) {
        int max = MediaRegistry.MAX_TEXTURE_SIZE;
        long slots = (long) Math.max(1, max / fw) * Math.max(1, max / fh);
        return slots >= frames && (long) fw * fh * 4 * frames <= GIF_BYTES_MAX;
    }

    /** Screen pixels per GUI pixel times the chat scale, as a whole number. */
    private static int screenScale() {
        try {
            var mc = net.minecraft.client.Minecraft.getInstance();
            return (int) Math.ceil(mc.getWindow().getGuiScale() * dev.rtmkrptn.modernchat.design.theme.Themes.chatScale());
        } catch (RuntimeException e) {
            return 2;
        }
    }

    private static void checkSourceSize(int w, int h, ModernChatConfig config) throws IOException {
        if (w <= 0 || h <= 0) throw new IOException(dev.rtmkrptn.modernchat.Lang.t("media.no_size"));
        if ((long) w * h > config.maxSourcePixels) {
            throw new IOException(dev.rtmkrptn.modernchat.Lang.t("media.too_many_pixels", w, h));
        }
    }

    private static ImageReader readerFor(ImageInputStream in, String formatName) throws IOException {
        if (in == null) throw new IOException(dev.rtmkrptn.modernchat.Lang.t("media.no_stream"));
        Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
        if (!readers.hasNext()) readers = ImageIO.getImageReadersByFormatName(formatName);
        if (!readers.hasNext()) throw new IOException(dev.rtmkrptn.modernchat.Lang.t("media.no_decoder", formatName));
        return readers.next();
    }

    /** Area-average resize in premultiplied space, so transparent edges do not go dark. */
    static int[] boxResize(int[] src, int sw, int sh, int dw, int dh) {
        if (sw == dw && sh == dh) return src.clone();
        int[] dst = new int[dw * dh];
        for (int dy = 0; dy < dh; dy++) {
            int y0 = (int) ((long) dy * sh / dh);
            int y1 = Math.max(y0 + 1, (int) ((long) (dy + 1) * sh / dh));
            for (int dx = 0; dx < dw; dx++) {
                int x0 = (int) ((long) dx * sw / dw);
                int x1 = Math.max(x0 + 1, (int) ((long) (dx + 1) * sw / dw));
                long a = 0, r = 0, g = 0, b = 0;
                for (int y = y0; y < y1; y++) {
                    int row = y * sw;
                    for (int x = x0; x < x1; x++) {
                        int p = src[row + x];
                        int pa = p >>> 24;
                        a += pa;
                        r += (long) ((p >> 16) & 0xFF) * pa;
                        g += (long) ((p >> 8) & 0xFF) * pa;
                        b += (long) (p & 0xFF) * pa;
                    }
                }
                int n = (y1 - y0) * (x1 - x0);
                int outA = (int) (a / n);
                if (a == 0) {
                    dst[dy * dw + dx] = 0;
                } else {
                    dst[dy * dw + dx] = outA << 24
                            | (int) (r / a) << 16
                            | (int) (g / a) << 8
                            | (int) (b / a);
                }
            }
        }
        return dst;
    }

    private static Node child(Node parent, String name) {
        if (parent == null) return null;
        for (Node n = parent.getFirstChild(); n != null; n = n.getNextSibling()) {
            if (name.equals(n.getNodeName())) return n;
        }
        return null;
    }

    private static String strAttr(Node node, String name, String fallback) {
        NamedNodeMap attrs = node.getAttributes();
        Node a = attrs == null ? null : attrs.getNamedItem(name);
        return a == null ? fallback : a.getNodeValue();
    }

    private static int intAttr(Node node, String name, int fallback) {
        try {
            return Integer.parseInt(strAttr(node, name, Integer.toString(fallback)));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}
