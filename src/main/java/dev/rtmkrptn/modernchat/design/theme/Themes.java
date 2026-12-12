package dev.rtmkrptn.modernchat.design.theme;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.rtmkrptn.modernchat.ModernChatClient;
import dev.rtmkrptn.modernchat.config.ModernChatConfig;
import dev.rtmkrptn.modernchat.design.Design;
import dev.rtmkrptn.modernchat.design.Look;

import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/**
 * The three styles' themes: loaded from {@code config/modernchat/themes/<style>.json} the first time
 * they are needed, made from the defaults when there is no file yet, saved when changed.
 *
 * <p>Also the chat's visual settings as vanilla reads them (text size, width, heights, line
 * spacing, opacities): Modern Chat's mixins hand vanilla's chat these, from the current style's
 * theme, in place of the options in vanilla's Chat Settings.
 */
public final class Themes {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final Map<Look, Theme> THEMES = new EnumMap<>(Look.class);

    private Themes() {
    }

    public static Theme current() {
        return of(Design.current().look());
    }

    public static synchronized Theme of(Look look) {
        Theme theme = THEMES.get(look);
        if (theme == null) {
            theme = load(look);
            THEMES.put(look, theme);
        }
        return theme;
    }

    private static Path file(Look look) {
        return ModernChatConfig.dir().resolve("themes").resolve(look.name().toLowerCase(Locale.ROOT) + ".json");
    }

    private static Theme load(Look look) {
        Theme defaults = Theme.defaults(look);
        Path file = file(look);
        if (Files.isRegularFile(file)) {
            try {
                Theme loaded = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), Theme.class);
                if (loaded != null) return loaded.valid(defaults);
            } catch (IOException | RuntimeException e) {
                ModernChatClient.LOGGER.warn("Could not read theme {}; using the defaults", file, e);
            }
        }
        save(look, defaults);
        return defaults;
    }

    /** {@code look}'s theme changed: checks it and lays the chat out again (see {@link #save}). */
    public static void touch(Look look) {
        Theme theme = of(look).valid(Theme.defaults(look));
        theme.changed();
        if (Minecraft.getInstance().level != null) ModernChatClient.refreshChatLayout();
    }

    /** Saves {@code look}'s theme after a change and lays the chat out again. */
    public static void changed(Look look) {
        touch(look);
        save(look);
    }

    public static void save(Look look) {
        save(look, of(look));
    }

    /** Puts {@code look}'s theme back to its defaults. */
    public static void reset(Look look) {
        synchronized (Themes.class) {
            THEMES.put(look, Theme.defaults(look));
        }
        changed(look);
    }

    private static void save(Look look, Theme theme) {
        Path file = file(look);
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, GSON.toJson(theme), StandardCharsets.UTF_8);
        } catch (IOException e) {
            ModernChatClient.LOGGER.warn("Could not save theme {}", file, e);
        }
    }

    // ---- vanilla's chat settings, from the theme ----

    /** Vanilla's Text Size value. */
    public static double chatScale() {
        return (double) current().textSize;
    }

    /** Vanilla's Width value (0 to 1 for 40 to 320 px). */
    public static double chatWidthValue() {
        return (current().width - 40) / 280.0 + 1e-6; // vanilla floors value * 280 + 40
    }

    /** Vanilla's Focused / Unfocused Height values (0 to 1 for 20 to 180 px). */
    public static double heightOpenValue() {
        return (current().heightOpen - 20) / 160.0 + 1e-6;
    }

    public static double heightClosedValue() {
        return (current().heightClosed - 20) / 160.0 + 1e-6;
    }

    public static double lineSpacing() {
        return current().lineSpacing;
    }

    /** Vanilla's Text Opacity value (vanilla draws text at value * 0.9 + 0.1). */
    public static double chatOpacityValue() {
        return Math.clamp((current().textOpacity - 0.1) / 0.9, 0, 1);
    }

    public static double backgroundOpacity() {
        return current().opacity;
    }
}
