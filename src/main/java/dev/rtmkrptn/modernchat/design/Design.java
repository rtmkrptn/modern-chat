package dev.rtmkrptn.modernchat.design;

import dev.rtmkrptn.modernchat.config.ModernChatConfig;
import dev.rtmkrptn.modernchat.design.classic.ClassicSystem;
import dev.rtmkrptn.modernchat.design.messenger.MessengerSystem;
import dev.rtmkrptn.modernchat.design.modern.ModernSystem;

/**
 * The three design systems, and the one the Chat style setting picks. Everything that depends on
 * the style asks {@link #current()} instead of checking the style itself.
 */
public final class Design {
    public static final DesignSystem CLASSIC = new ClassicSystem();
    public static final DesignSystem MODERN = new ModernSystem();
    public static final DesignSystem MESSENGER = new MessengerSystem();

    private Design() {
    }

    public static DesignSystem current() {
        return of(Look.parse(ModernChatConfig.get().chatStyle));
    }

    public static DesignSystem of(Look look) {
        return switch (look) {
            case CLASSIC -> CLASSIC;
            case MODERN -> MODERN;
            case MESSENGER -> MESSENGER;
        };
    }
}
