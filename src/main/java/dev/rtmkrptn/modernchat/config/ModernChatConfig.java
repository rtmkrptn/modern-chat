package dev.rtmkrptn.modernchat.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.rtmkrptn.modernchat.ModernChatClient;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Plain JSON config at {@code config/modernchat.json}. Edit by hand or with {@code /modernchat} commands;
 * {@code /modernchat reload} picks up manual edits.
 */
public final class ModernChatConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private static final int CURRENT_VERSION = 3;

    private static ModernChatConfig instance = new ModernChatConfig();

    // ---- media ------------------------------------------------------------------------------
    /**
     * How pictures and GIFs behind chat links show: "inline" (loaded as the message arrives, in
     * place of the link), "hover" (the link stays; hovering it shows a preview) or "link" (just
     * the link, nothing loaded). Loading a picture shows your IP address to the site it is on.
     */
    public String mediaMode = "inline";

    /** Before mediaMode: true for "inline", false for a click-to-show button (now "hover"). Read once. */
    public @org.jspecify.annotations.Nullable Boolean autoLoadMedia;

    // ---- look -------------------------------------------------------------------------------
    /**
     * The chat look: "classic" (vanilla), "modern" (message cards, heads, coloured names, times,
     * the new input bar) or "messenger" (Telegram-style bubbles, your own on the right).
     */
    public String chatStyle = "modern";
    /** Replaced by {@link #chatStyle}; read once from older files, then dropped. */
    public @org.jspecify.annotations.Nullable Boolean modernChat;
    /** Chat scrolls by pixels and glides, like a messenger. Off: vanilla's whole-line steps. */
    public boolean smoothScroll = true;
    /**
     * Lay chat out by message (chat/view/ChatView): one layout a frame that drawing and the mouse
     * both use, with an animation per message. Off: the older per-line corrections (FadeCollapse).
     */
    public boolean newRenderer = true;
    /**
     * In a server's own chat format ("(G) [VIP] Name #clan » hi"), show only the player's name:
     * ranks, clan tags and channel markers are left out. Off: the whole sender part is kept.
     */
    public boolean antiJunk = false;
    /** With chat closed, a card fades out as a whole, from its newest message. Off: each message on its own. */
    public boolean fadeByGroup = true;
    /** How long a message stays in the closed chat, in seconds (vanilla: 10). Then it goes, as its style animates it. */
    public int closedChatSeconds = 10;
    /**
     * With chat closed, this many newest messages (anyone's) never fade. 0: off;
     * {@link #KEEP_LAST_GROUP}: the newest group (card, or run of bubbles), however many messages it has.
     */
    public int keepLastMessages = 0;
    public static final int KEEP_LAST_GROUP = -1;
    /** Whether {@link #keepLastMessages} also keeps system messages. Off: only players' messages stay. */
    public boolean keepSystemMessages = false;
    /** Whether {@link #keepLastMessages} also keeps messages with links, pictures or GIFs. Off: they fade as usual. */
    public boolean keepMediaMessages = true;
    /**
     * Messages from one player join into one card while each follows the one before within this
     * many seconds (and nothing else was said in between). 0 turns grouping off.
     */
    public int groupWindowSeconds = 60;
    /**
     * Anti-spam: once someone sends the same message more than this many times in a row (each
     * within a minute of the last), further copies are hidden on this client. 0 turns it off.
     */
    public int antiSpamRepeats = 3;
    /**
     * Links to web pages (a video, an article): "inline" shows a preview card (site, title,
     * description, picture) in place of the link, "hover" shows it while the link is hovered, "off"
     * loads nothing.
     */
    public String webPreviewMode = "hover";

    /** Before webPreviewMode: true for "inline", false for "off". Read once. */
    public @org.jspecify.annotations.Nullable Boolean previewWebPages;

    /** Bumped when defaults change in a way existing config files should pick up. */
    public int configVersion = CURRENT_VERSION;

    public int maxDownloadBytes = 8 * 1024 * 1024;
    /** Per-frame limit on the source image (width x height), checked before decoding. */
    public int maxSourcePixels = 4096 * 4096;
    public int maxGifFrames = 120;
    /** Width x height x frames limit, so a small-looking GIF cannot become a decompression bomb. */
    public long maxGifTotalPixels = 150_000_000L;
    /** Largest on-screen size of inline media, in chat pixels. */
    public int maxImageWidth = 160;
    /**
     * Sharpness of pictures and GIFs: "low" (the game's own pixels), "normal" (pictures twice as
     * sharp), "high" (pictures at screen resolution, GIFs up to twice) or "best" (both at screen
     * resolution). Higher uses more memory; never sharper than the source.
     */
    public String mediaQuality = "normal";
    public int maxImageHeight = 90;
    public int maxMediaPerMessage = 3;
    public int maxAnimatingGifs = 6;
    public int textureMemoryBudgetMb = 96;

    // ---- emoji ------------------------------------------------------------------------------
    /** Show emoji in chat in colour (Twemoji) instead of the font's black-and-white symbols. */
    public boolean colorEmoji = true;
    /** The user's own GIPHY API key, for GIF search in the picker. Empty: GIF search is off. */
    public String giphyApiKey = "";
    /** Most recent first, for the picker's "Frequently used" row. */
    public List<String> recentEmoji = new ArrayList<>();
    public boolean expandEmojiInOutgoingChat = true;
    /** Extra or overriding shortcodes, without colons: {"shrug": "¯\\_(ツ)_/¯"}. */
    public Map<String, String> customEmoji = new LinkedHashMap<>();

    // ---- input bar --------------------------------------------------------------------------
    /**
     * The buttons in the input bar, left to right, by action id. Null: as Modern Chat and other
     * mods suggest. The rest wait in the shade behind "more".
     */
    public @org.jspecify.annotations.Nullable List<String> inputBar;
    /** Action ids the player has had the chance to arrange: a new mod's button that asks for the bar goes there once. */
    public List<String> knownActions = new ArrayList<>();
    /**
     * Shortcuts in open chat by action id, as "primary+alt+shift+key" (key: the game's key code).
     * An empty value means none; a missing one, the action's default.
     */
    public Map<String, String> chatShortcuts = new LinkedHashMap<>();
    /** The player's own buttons. */
    public List<CustomButton> customButtons = new ArrayList<>();

    // ---- clipboard --------------------------------------------------------------------------
    public int clipboardHistorySize = 50;
    /**
     * Off by default: only text copied while the game window has focus is recorded, so a
     * password copied in a browser before alt-tabbing in is not written to the history file.
     */
    public boolean clipboardCaptureExternalCopies = false;
    public boolean clipboardPersist = true;
    public int clipboardMaxEntryChars = 4096;

    // ---- coordinates ------------------------------------------------------------------------
    /** Placeholders: {x} {y} {z} {dimension}. */
    public String coordsFormat = "{x}, {y}, {z} in {dimension}";

    public static ModernChatConfig get() {
        return instance;
    }

    public static Path dir() {
        return FabricLoader.getInstance().getConfigDir().resolve("modernchat");
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("modernchat.json");
    }

    /**
     * Until 1.0.0 the mod was called ChatKit: its settings, themes and clipboard history were in
     * {@code config/chatkit.json} and {@code config/chatkit/}, its keys under {@code key.chatkit.*}.
     * They move over once, on the first launch, and only where nothing new is there yet.
     */
    public static void moveOldFiles() {
        Path config = FabricLoader.getInstance().getConfigDir();
        move(config.resolve("chatkit.json"), file());
        move(config.resolve("chatkit"), dir());
        Path options = FabricLoader.getInstance().getGameDir().resolve("options.txt");
        try {
            if (!Files.isRegularFile(options)) return;
            String text = Files.readString(options, StandardCharsets.UTF_8);
            if (!text.contains("key_key.chatkit.") || text.contains("key_key.modernchat.")) return;
            Path temp = options.resolveSibling("options.txt.modernchat-tmp");
            Files.writeString(temp, text.replace("key_key.chatkit.", "key_key.modernchat."), StandardCharsets.UTF_8);
            Files.move(temp, options, java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE);
            ModernChatClient.LOGGER.info("Moved the old ChatKit key bindings in options.txt to Modern Chat");
        } catch (IOException | RuntimeException e) {
            ModernChatClient.LOGGER.warn("Could not move the old ChatKit key bindings", e);
        }
    }

    private static void move(Path from, Path to) {
        if (!Files.exists(from) || Files.exists(to)) return;
        try {
            Files.move(from, to);
            ModernChatClient.LOGGER.info("Moved {} to {}", from.getFileName(), to.getFileName());
        } catch (IOException e) {
            ModernChatClient.LOGGER.warn("Could not move {} to {}", from, to, e);
        }
    }

    public static void load() {
        Path file = file();
        if (Files.exists(file)) {
            try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                com.google.gson.JsonObject json = GSON.fromJson(reader, com.google.gson.JsonObject.class);
                ModernChatConfig loaded = json == null ? null : GSON.fromJson(json, ModernChatConfig.class);
                if (loaded != null) {
                    int version = json.has("configVersion") ? json.get("configVersion").getAsInt() : 1;
                    if (version < 3) {
                        // Version 3 made pictures load automatically from any site; older files
                        // only had the old "off" default, never a user choice.
                        loaded.autoLoadMedia = null;
                        loaded.mediaMode = "inline";
                        loaded.previewWebPages = null;
                        loaded.webPreviewMode = "hover";
                    }
                    if (loaded.previewWebPages != null) {
                        if (!json.has("webPreviewMode")) loaded.webPreviewMode = loaded.previewWebPages ? "inline" : "off";
                        loaded.previewWebPages = null;
                    }
                    if (loaded.autoLoadMedia != null) {
                        if (!json.has("mediaMode")) loaded.mediaMode = loaded.autoLoadMedia ? "inline" : "hover";
                        loaded.autoLoadMedia = null;
                    }
                    if (loaded.modernChat != null) {
                        if (!json.has("chatStyle")) loaded.chatStyle = loaded.modernChat ? "modern" : "classic";
                        loaded.modernChat = null;
                    }
                    loaded.configVersion = CURRENT_VERSION;
                    instance = loaded.sanitized();
                }
            } catch (Exception e) {
                ModernChatClient.LOGGER.error("Could not read {}, using defaults", file, e);
                instance = new ModernChatConfig();
            }
        }
        save(); // writes defaults on first run and adds fields introduced by newer versions
    }

    public static void save() {
        Path file = file();
        try {
            Files.createDirectories(file.getParent());
            try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
                GSON.toJson(instance, writer);
            }
        } catch (IOException e) {
            ModernChatClient.LOGGER.error("Could not write {}", file, e);
        }
    }

    private ModernChatConfig sanitized() {
        ModernChatConfig d = new ModernChatConfig();
        if (customEmoji == null) customEmoji = new LinkedHashMap<>();
        if (knownActions == null) knownActions = new ArrayList<>();
        if (chatShortcuts == null) chatShortcuts = new LinkedHashMap<>();
        if (customButtons == null) customButtons = new ArrayList<>();
        customButtons.removeIf(b -> b == null || b.id == null || !b.id.startsWith("custom:"));
        if (coordsFormat == null || coordsFormat.isBlank()) coordsFormat = d.coordsFormat;
        maxDownloadBytes = clamp(maxDownloadBytes, 1024, 64 * 1024 * 1024);
        maxSourcePixels = clamp(maxSourcePixels, 1, 8192 * 8192);
        maxGifFrames = clamp(maxGifFrames, 1, 1000);
        closedChatSeconds = clamp(closedChatSeconds, 1, 3600);
        maxGifTotalPixels = Math.max(1, maxGifTotalPixels);
        maxImageWidth = clamp(maxImageWidth, 16, 320);
        maxImageHeight = clamp(maxImageHeight, 9, 240);
        maxMediaPerMessage = clamp(maxMediaPerMessage, 0, 15);
        keepLastMessages = clamp(keepLastMessages, KEEP_LAST_GROUP, 100);
        if (!java.util.List.of("low", "normal", "high", "best").contains(mediaQuality)) mediaQuality = d.mediaQuality;
        if (!java.util.List.of("inline", "hover", "link").contains(mediaMode)) mediaMode = d.mediaMode;
        if (!java.util.List.of("inline", "hover", "off").contains(webPreviewMode)) webPreviewMode = d.webPreviewMode;
        maxAnimatingGifs = clamp(maxAnimatingGifs, 0, 64);
        textureMemoryBudgetMb = clamp(textureMemoryBudgetMb, 8, 2048);
        clipboardHistorySize = clamp(clipboardHistorySize, 1, 1000);
        clipboardMaxEntryChars = clamp(clipboardMaxEntryChars, 16, 1 << 20);
        return this;
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
