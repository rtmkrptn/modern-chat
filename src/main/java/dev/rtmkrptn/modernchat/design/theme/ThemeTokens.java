package dev.rtmkrptn.modernchat.design.theme;

import dev.rtmkrptn.modernchat.design.token.Token;
import dev.rtmkrptn.modernchat.design.token.Values;
import org.jspecify.annotations.Nullable;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.Function;

import static dev.rtmkrptn.modernchat.design.token.DesignTokens.*;

/**
 * Which design tokens a theme file holds, and where. A token a theme holds is read from the
 * theme; every other token keeps its design system's value.
 */
public final class ThemeTokens {
    private static final Map<Token<?>, Function<Theme, ?>> READ = new IdentityHashMap<>();

    static {
        READ.put(SURFACE_PAD_X, t -> t.padX);
        READ.put(SURFACE_PAD_Y, t -> t.padY);
        READ.put(GAP_IN_RUN, t -> t.gapJoined);
        READ.put(GAP_BETWEEN, t -> t.gapSeparate);
        READ.put(ROUNDNESS, t -> t.roundness);
        READ.put(SURFACE_OPACITY, t -> t.opacity);
        READ.put(SPEED, t -> t.speed);
        READ.put(BOUNCE, t -> t.bounce);
        READ.put(SURFACE, t -> t.rgb(Theme.Color.SURFACE));
        READ.put(OWN_SURFACE, t -> t.rgb(Theme.Color.OWN_SURFACE));
        READ.put(SERVICE_SURFACE, t -> t.rgb(Theme.Color.SERVICE));
        READ.put(ACCENT, t -> t.rgb(Theme.Color.ACCENT));
        READ.put(DIVIDER, t -> t.rgb(Theme.Color.DIVIDER));
        READ.put(OWN_DIVIDER, t -> t.rgb(Theme.Color.OWN_DIVIDER));
        READ.put(TIME, t -> t.rgb(Theme.Color.TIME));
        READ.put(OWN_TIME, t -> t.rgb(Theme.Color.OWN_TIME));
    }

    private ThemeTokens() {
    }

    /** {@code token}'s value in {@code theme}, or null when themes don't hold it. */
    public static <T> @Nullable T read(Theme theme, Token<T> token) {
        Function<Theme, ?> read = READ.get(token);
        return read == null ? null : token.type().cast(read.apply(theme));
    }

    /** Fills {@code theme} with a design system's values as designed. */
    static void fill(Theme theme, Values designed) {
        theme.padX = designed.px(SURFACE_PAD_X);
        theme.padY = designed.px(SURFACE_PAD_Y);
        theme.gapJoined = designed.px(GAP_IN_RUN);
        theme.gapSeparate = designed.px(GAP_BETWEEN);
        theme.roundness = designed.px(ROUNDNESS);
        theme.opacity = designed.number(SURFACE_OPACITY);
        theme.speed = designed.number(SPEED);
        theme.bounce = designed.number(BOUNCE);
        theme.surface = Theme.hex(designed.px(SURFACE));
        theme.ownSurface = Theme.hex(designed.px(OWN_SURFACE));
        theme.serviceSurface = Theme.hex(designed.px(SERVICE_SURFACE));
        theme.accent = Theme.hex(designed.px(ACCENT));
        theme.divider = Theme.hex(designed.px(DIVIDER));
        theme.ownDivider = Theme.hex(designed.px(OWN_DIVIDER));
        theme.time = Theme.hex(designed.px(TIME));
        theme.ownTime = Theme.hex(designed.px(OWN_TIME));
        theme.changed();
    }
}
