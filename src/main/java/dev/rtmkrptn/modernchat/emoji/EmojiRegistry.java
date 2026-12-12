package dev.rtmkrptn.modernchat.emoji;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import dev.rtmkrptn.modernchat.ModernChatClient;
import dev.rtmkrptn.modernchat.config.ModernChatConfig;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * {@code :shortcode:} to emoji.
 *
 * <p>Expansion happens on the sender's side, before the message is signed and sent, so what goes
 * over the wire is ordinary Unicode. Every player sees the emoji, with or without the mod, drawn
 * by Minecraft's own font. The built-in table uses single code points only, because the vanilla
 * font has no colour emoji and draws ZWJ sequences as separate glyphs.
 */
public final class EmojiRegistry {
    public static final Pattern SHORTCODE = Pattern.compile(":([a-z0-9_+\\-]{1,32}):");

    private static Map<String, String> builtIn = Map.of();
    private static TreeMap<String, String> all = new TreeMap<>();

    private EmojiRegistry() {
    }

    public static void load() {
        if (builtIn.isEmpty()) {
            try (InputStream in = EmojiRegistry.class.getResourceAsStream("/assets/modernchat/emoji.json")) {
                if (in != null) {
                    Map<String, String> m = new Gson().fromJson(new InputStreamReader(in, StandardCharsets.UTF_8),
                            new TypeToken<Map<String, String>>() { }.getType());
                    builtIn = m == null ? Map.of() : Map.copyOf(m);
                }
            } catch (Exception e) {
                ModernChatClient.LOGGER.error("Could not read the built-in emoji table", e);
            }
        }
        TreeMap<String, String> merged = new TreeMap<>(builtIn);
        ModernChatConfig.get().customEmoji.forEach((k, v) -> {
            if (k != null && v != null && !v.isEmpty()) merged.put(k.toLowerCase(Locale.ROOT).replace(":", ""), v);
        });
        all = merged;
    }

    public static String get(String name) {
        return all.get(name.toLowerCase(Locale.ROOT));
    }

    public static Map<String, String> all() {
        return Collections.unmodifiableMap(all);
    }

    /** Replaces every known {@code :name:}; unknown ones are left exactly as typed. */
    public static String expand(String text) {
        if (text.indexOf(':') < 0) return text;
        Matcher m = SHORTCODE.matcher(text);
        StringBuilder out = new StringBuilder(text.length());
        while (m.find()) {
            String emoji = all.get(m.group(1));
            m.appendReplacement(out, Matcher.quoteReplacement(emoji != null ? emoji : m.group()));
        }
        m.appendTail(out);
        return out.toString();
    }

    /** Shortcode names starting with {@code prefix}, alphabetically, at most {@code limit}. */
    public static List<String> complete(String prefix, int limit) {
        String p = prefix.toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (String key : all.tailMap(p, true).keySet()) {
            if (!key.startsWith(p) || out.size() >= limit) break;
            out.add(key);
        }
        return out;
    }
}
