package dev.rtmkrptn.modernchat.design.token;

import dev.rtmkrptn.modernchat.design.motion.Curve;

import static dev.rtmkrptn.modernchat.design.token.DesignTokens.*;

/**
 * Values every design system starts from: the spacing scale, the game's own measures, and the
 * colours a style without a use for them still keeps in its theme. A system's table builds on
 * this one and replaces what it designs itself.
 */
public final class BaseTokens {
    public static final TokenTable TABLE = TokenTable.builder()
            .set(SPACE_XS, 1)
            .set(SPACE_S, 2)
            .set(SPACE_M, 4)
            .set(SPACE_L, 8)
            .set(VANILLA_CHAT_BOTTOM, 40)
            .set(CHAT_ORIGIN_X, 4)
            .set(SCREEN_MARGIN, 2)
            .set(INPUT_BAR_HEIGHT, 16)
            .set(EDGE, 0)
            .set(SURFACE_PAD_X, 0)
            .set(SURFACE_PAD_Y, 0)
            .set(GAP_IN_RUN, 0)
            .set(GAP_BETWEEN, 0)
            .set(ROUNDNESS, 0)
            .set(SURFACE_OPACITY, 0.75f)
            // A Minecraft skin's face is 8 by 8.
            .set(HEAD, 8)
            .derive(TIME_GAP, v -> v.px(SPACE_L))
            .set(SURFACE, 0x14171D)
            .set(OWN_SURFACE, 0x16273F)
            .set(SERVICE_SURFACE, 0x0E1621)
            .set(ACCENT, 0x5B8CFF)
            .set(DIVIDER, 0x2A303A)
            .set(OWN_DIVIDER, 0x2A4466)
            .set(TIME, 0x7C8594)
            .set(OWN_TIME, 0x8FB3D9)
            .set(MEDIA_RING_WIDTH, 4)
            .set(MEDIA_RING_INSET, 1)
            .set(MEDIA_RING, 0xFFFFFF)
            .set(MEDIA_RING_OPACITY, 0.95f)
            .set(MEDIA_RING_TRACK_OPACITY, 0.28f)
            .set(MEDIA_BADGE, 14)
            .derive(MEDIA_BADGE_INSET, v -> v.px(SPACE_M) + v.px(SPACE_S))
            .set(MEDIA_BADGE_BACKDROP, 0x000000)
            .set(MEDIA_BADGE_BACKDROP_OPACITY, 0.55f)
            .set(MEDIA_BADGE_ICON, 0xFFFFFF)
            // Pictures round off like the surfaces they sit in.
            .derive(MEDIA_ROUNDNESS, v -> v.px(ROUNDNESS))
            .derive(MEDIA_LABEL_INSET, v -> v.px(SPACE_S))
            .derive(MEDIA_LABEL_PAD_X, v -> v.px(SPACE_S))
            .derive(MEDIA_LABEL_PAD_Y, v -> v.px(SPACE_XS))
            .set(MEDIA_LOADING, 0x808080)
            .set(MEDIA_LOADING_OPACITY, 0.38f)
            // The input bar: a 14 wide button holds an 8 pixel icon with room around it.
            .set(BAR_BUTTON_WIDTH, 14)
            .set(BAR_BUTTON_HEIGHT, 12)
            .set(BAR_LABEL_PAD, 5)
            .set(INPUT_MIN_WIDTH, 96)
            .set(SHADE_COLUMNS, 4)
            .set(SHADE_MAX_ROWS, 3)
            .set(SHADE_TILE_WIDTH, 62)
            .set(SHADE_TILE_HEIGHT, 30)
            .derive(SHADE_PAD, v -> v.px(SPACE_M) + v.px(SPACE_S))
            .derive(SHADE_GAP, v -> v.px(SPACE_S))
            .set(SHADE_HEADER, 12)
            .set(EDIT_BADGE, 7)
            .set(CHROME_PANEL, 0x161A20)
            .set(CHROME_PANEL_OPACITY, 0.95f)
            .set(CHROME_EDGE, 0x3A404C)
            .set(CHROME_TILE, 0x20252D)
            .set(CHROME_TILE_HOVER, 0x2A303A)
            .set(CHROME_HOVER_WASH, 0.25f)
            .set(CHROME_ICON, 0xAAB2BF)
            .set(CHROME_ICON_HOVER, 0xFFFFFF)
            .set(CHROME_ICON_OFF, 0x555B66)
            .set(CHROME_ICON_ACTIVE, 0xFF5A5A)
            .set(CHROME_TEXT, 0xFFFFFF)
            .set(CHROME_MUTED, 0x8A93A3)
            .derive(CHROME_ADD, v -> v.get(ACCENT))
            .set(CHROME_REMOVE, 0xFF6B6B)
            .set(CHROME_BADGE_MARK, 0xFFFFFF)
            .set(SPEED, 1f)
            .set(BOUNCE, 0f)
            .set(OPEN_SLIDE, 0f)
            .set(SCROLL, Curve.ease(16f))
            .set(GROW_IN, true)
            .build();

    private BaseTokens() {
    }
}
