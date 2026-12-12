package dev.rtmkrptn.modernchat;

import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * Modern Chat's text in the player's game language: keys under {@code modernchat.} in
 * {@code assets/modernchat/lang/}. Languages without a file fall back to English.
 */
public final class Lang {
    private Lang() {
    }

    /** The text for {@code modernchat.<key>}, now, in the game's language. */
    public static String t(String key, Object... args) {
        return I18n.get("modernchat." + key, args);
    }

    /** A component for {@code modernchat.<key>}: follows the game's language even after it changes. */
    public static MutableComponent c(String key, Object... args) {
        return Component.translatable("modernchat." + key, args);
    }
}
