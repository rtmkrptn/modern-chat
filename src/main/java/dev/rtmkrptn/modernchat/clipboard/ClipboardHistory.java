package dev.rtmkrptn.modernchat.clipboard;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import dev.rtmkrptn.modernchat.ModernChatClient;
import dev.rtmkrptn.modernchat.config.ModernChatConfig;
import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Text clipboard history, newest first.
 *
 * <p>Entries come from two places: every {@code KeyboardHandler.setClipboard} call (copies made in
 * game, including chat and F3+C), and a light poll of the system clipboard that records a change
 * only if the game window had focus both before and after it. Text copied in another app before
 * alt-tabbing in is not recorded unless {@code clipboardCaptureExternalCopies} is on.
 *
 * <p>Text only: Minecraft exposes no image clipboard API.
 *
 * <p>Render thread only.
 */
public final class ClipboardHistory {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final int POLL_INTERVAL_TICKS = 10;
    private static final int SAVE_DELAY_TICKS = 100;

    private static final List<String> ENTRIES = new ArrayList<>();
    private static String lastSeen;
    private static boolean wasFocused;
    private static int pollCountdown;
    private static int saveCountdown = -1;
    /** Set while Modern Chat itself writes to the clipboard, so restoring an old entry does not reorder. */
    private static boolean suppressRecord;

    private ClipboardHistory() {
    }

    public static List<String> entries() {
        return Collections.unmodifiableList(ENTRIES);
    }

    /** Called for copies made inside the game. */
    public static void onSetClipboard(String text) {
        lastSeen = text;
        if (!suppressRecord) record(text);
    }

    /** Puts an entry back on the system clipboard and moves it to the top. */
    public static void copy(String text) {
        suppressRecord = true;
        try {
            Minecraft.getInstance().keyboardHandler.setClipboard(text);
        } finally {
            suppressRecord = false;
        }
        record(text);
    }

    public static void remove(String text) {
        if (ENTRIES.remove(text)) markDirty();
    }

    public static void clear() {
        ENTRIES.clear();
        markDirty();
    }

    public static void tick(Minecraft mc) {
        if (saveCountdown > 0 && --saveCountdown == 0) save();
        if (--pollCountdown > 0) return;
        pollCountdown = POLL_INTERVAL_TICKS;

        boolean focused = mc.isWindowActive();
        if (!focused) {
            wasFocused = false;
            return;
        }
        String now;
        try {
            now = mc.keyboardHandler.getClipboard();
        } catch (RuntimeException e) {
            return;
        }
        if (now != null && !now.equals(lastSeen)) {
            boolean copiedHere = wasFocused;
            if (copiedHere || ModernChatConfig.get().clipboardCaptureExternalCopies) record(now);
        }
        lastSeen = now;
        wasFocused = true;
    }

    private static void record(String text) {
        ModernChatConfig config = ModernChatConfig.get();
        if (text == null || text.isBlank() || text.length() > config.clipboardMaxEntryChars) return;
        ENTRIES.remove(text);
        ENTRIES.addFirst(text);
        while (ENTRIES.size() > config.clipboardHistorySize) ENTRIES.removeLast();
        markDirty();
    }

    private static void markDirty() {
        if (ModernChatConfig.get().clipboardPersist) saveCountdown = SAVE_DELAY_TICKS;
    }

    private static Path file() {
        return ModernChatConfig.dir().resolve("clipboard.json");
    }

    public static void load() {
        ENTRIES.clear();
        if (!ModernChatConfig.get().clipboardPersist) return;
        Path file = file();
        if (!Files.exists(file)) return;
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            List<String> loaded = GSON.fromJson(reader, new TypeToken<List<String>>() { }.getType());
            if (loaded != null) {
                for (String s : loaded) {
                    if (s != null && !s.isBlank() && ENTRIES.size() < ModernChatConfig.get().clipboardHistorySize) ENTRIES.add(s);
                }
            }
        } catch (Exception e) {
            ModernChatClient.LOGGER.error("Could not read clipboard history", e);
        }
    }

    public static void save() {
        saveCountdown = -1;
        Path file = file();
        try {
            if (!ModernChatConfig.get().clipboardPersist) {
                Files.deleteIfExists(file);
                return;
            }
            Files.createDirectories(file.getParent());
            Path tmp = file.resolveSibling("clipboard.json.tmp");
            try (Writer writer = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
                GSON.toJson(ENTRIES, writer);
            }
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            ModernChatClient.LOGGER.error("Could not save clipboard history", e);
        }
    }
}
