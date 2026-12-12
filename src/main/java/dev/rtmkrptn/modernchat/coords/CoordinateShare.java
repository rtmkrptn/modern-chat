package dev.rtmkrptn.modernchat.coords;

import dev.rtmkrptn.modernchat.ModernChatClient;
import dev.rtmkrptn.modernchat.config.ModernChatConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/**
 * Shares your position as ordinary chat text, the same as typing it by hand.
 *
 * <p>A server cannot stop a client mod from knowing its own position. Respecting
 * {@code reducedDebugInfo} is Modern Chat's own choice: when the server hides coordinates from the
 * debug screen, Modern Chat does not share them either. This is deliberately not configurable.
 */
public final class CoordinateShare {
    /** The built-in format: with it, the whole message is written in the player's game language. */
    private static final String DEFAULT_FORMAT = "{x}, {y}, {z} in {dimension}";

    private CoordinateShare() {
    }

    public static boolean allowed(Minecraft mc) {
        LocalPlayer player = mc.player;
        return player != null && !player.isReducedDebugInfo();
    }

    /** The formatted coordinates, or {@code null} if sharing is not allowed right now. */
    public static @Nullable String format(Minecraft mc) {
        if (!allowed(mc)) return null;
        LocalPlayer player = mc.player;
        BlockPos pos = player.blockPosition();
        Identifier dim = player.level().dimension().identifier();
        String x = Integer.toString(pos.getX());
        String y = Integer.toString(pos.getY());
        String z = Integer.toString(pos.getZ());
        String format = ModernChatConfig.get().coordsFormat;
        if (DEFAULT_FORMAT.equals(format)) {
            // In the language the player plays in, preposition and all ("в Верхнем мире").
            String key = vanillaDimension(dim);
            return key != null ? I18n.get("modernchat.coords." + key, x, y, z)
                    : I18n.get("modernchat.coords.other", x, y, z, dim.toString());
        }
        return format
                .replace("{x}", Integer.toString(pos.getX()))
                .replace("{y}", Integer.toString(pos.getY()))
                .replace("{z}", Integer.toString(pos.getZ()))
                .replace("{dimension}", dimensionName(dim));
    }

    public static void sendToChat(Minecraft mc) {
        String text = format(mc);
        if (text == null) {
            tellDisabled();
            return;
        }
        if (mc.getConnection() == null) return;
        mc.getConnection().sendChat(text);
    }

    public static void copyToClipboard(Minecraft mc) {
        String text = format(mc);
        if (text == null) {
            tellDisabled();
            return;
        }
        mc.keyboardHandler.setClipboard(text);
        ModernChatClient.notify(Component.translatable("modernchat.coords.copied", text).withStyle(ChatFormatting.GRAY));
    }

    public static void tellDisabled() {
        ModernChatClient.notify(Component.translatable("modernchat.coords.disabled").withStyle(ChatFormatting.GRAY));
    }

    /** overworld, the_nether or the_end; null for any other dimension. */
    private static @Nullable String vanillaDimension(Identifier dim) {
        if (!"minecraft".equals(dim.getNamespace())) return null;
        return switch (dim.getPath()) {
            case "overworld", "the_nether", "the_end" -> dim.getPath();
            default -> null;
        };
    }

    /** The dimension's name for a custom {@code {dimension}} format, in the game's language. */
    static String dimensionName(Identifier dim) {
        String key = vanillaDimension(dim);
        return key != null ? I18n.get("modernchat.coords.name." + key) : dim.toString();
    }
}
