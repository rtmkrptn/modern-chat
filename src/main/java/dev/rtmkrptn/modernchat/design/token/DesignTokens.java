package dev.rtmkrptn.modernchat.design.token;

import dev.rtmkrptn.modernchat.design.motion.Curve;

/**
 * The tokens every design system understands: the shared vocabulary of chat design. Each system
 * gives them its own values (its {@code *Tokens} table); a system's own tokens, which mean
 * something only in that style, are declared next to its table.
 */
public final class DesignTokens {
    // ---- spacing scale ----
    public static final Token<Integer> SPACE_XS = Token.px("space.xs", "The smallest spacing step: details.");
    public static final Token<Integer> SPACE_S = Token.px("space.s", "Spacing between things that belong together.");
    public static final Token<Integer> SPACE_M = Token.px("space.m", "Spacing inside a surface.");
    public static final Token<Integer> SPACE_L = Token.px("space.l", "Spacing between things that are separate.");

    // ---- the game around the chat ----
    public static final Token<Integer> VANILLA_CHAT_BOTTOM = Token.px("game.chatBottom",
            "How far above the screen's bottom the game puts the chat's bottom line.");
    public static final Token<Integer> CHAT_ORIGIN_X = Token.px("game.chatOriginX",
            "How far right of the screen's edge the game starts the chat, before the chat's scale.");
    public static final Token<Integer> SCREEN_MARGIN = Token.px("game.screenMargin",
            "The game's margin between the screen's edge and the chat input.");
    public static final Token<Integer> INPUT_BAR_HEIGHT = Token.px("input.height", "Height of the chat input bar.");

    // ---- message surfaces ----
    public static final Token<Integer> EDGE = Token.px("chat.edge",
            "Chat-local x where message surfaces start: the chat area's left edge.");
    public static final Token<Integer> SURFACE_PAD_X = Token.px("surface.padX",
            "Between a message surface's side and its text.");
    public static final Token<Integer> SURFACE_PAD_Y = Token.px("surface.padY",
            "Above a surface's first line and below its last.");
    public static final Token<Integer> GAP_IN_RUN = Token.px("gap.inRun",
            "Between two messages of one run: one card, or bubbles from one player that belong together.");
    public static final Token<Integer> GAP_BETWEEN = Token.px("gap.between", "Between separate messages or runs.");
    public static final Token<Integer> ROUNDNESS = Token.level("surface.roundness",
            "How rounded surface corners are: 0 is square (see Corners).");
    public static final Token<Float> SURFACE_OPACITY = Token.opacity("surface.opacity", "How solid message surfaces are.");
    public static final Token<Integer> HEAD = Token.px("head.size", "Size of a sender's head.");
    public static final Token<Integer> TIME_GAP = Token.px("time.gap", "Between a message's text and its time.");

    // ---- colours ----
    public static final Token<Integer> SURFACE = Token.rgb("color.surface", "Everyone else's message surfaces.");
    public static final Token<Integer> OWN_SURFACE = Token.rgb("color.ownSurface", "Your own message surfaces.");
    public static final Token<Integer> SERVICE_SURFACE = Token.rgb("color.serviceSurface",
            "Service notes: joins, deaths, command replies.");
    public static final Token<Integer> ACCENT = Token.rgb("color.accent", "The accent on your own messages.");
    public static final Token<Integer> DIVIDER = Token.rgb("color.divider",
            "The line between messages of one card, on everyone else's.");
    public static final Token<Integer> OWN_DIVIDER = Token.rgb("color.ownDivider",
            "The line between messages of one card, on your own.");
    public static final Token<Integer> TIME = Token.rgb("color.time", "The time on everyone else's messages.");
    public static final Token<Integer> OWN_TIME = Token.rgb("color.ownTime", "The time on your own messages.");

    // ---- over media ----
    public static final Token<Integer> MEDIA_RING_WIDTH = Token.fine("media.ringWidth",
            "Thickness of the ring showing how far media has played.");
    public static final Token<Integer> MEDIA_RING_INSET = Token.fine("media.ringInset",
            "How far inside the media's edge that ring runs.");
    public static final Token<Integer> MEDIA_RING = Token.rgb("media.ring", "The progress ring's colour.");
    public static final Token<Float> MEDIA_RING_OPACITY = Token.opacity("media.ringOpacity",
            "How solid the part of the ring already played is.");
    public static final Token<Float> MEDIA_RING_TRACK_OPACITY = Token.opacity("media.ringTrackOpacity",
            "How solid the part of the ring still to play is.");
    public static final Token<Integer> MEDIA_BADGE = Token.px("media.badge", "Size of the round badge saying whether media has sound.");
    public static final Token<Integer> MEDIA_BADGE_INSET = Token.px("media.badgeInset",
            "How far above the media's bottom edge the badge sits.");
    public static final Token<Integer> MEDIA_BADGE_BACKDROP = Token.rgb("media.badgeBackdrop", "The badge's round backdrop.");
    public static final Token<Float> MEDIA_BADGE_BACKDROP_OPACITY = Token.opacity("media.badgeBackdropOpacity",
            "How solid the badge's backdrop is.");
    public static final Token<Integer> MEDIA_BADGE_ICON = Token.rgb("media.badgeIcon", "The badge's speaker icon.");
    public static final Token<Integer> MEDIA_ROUNDNESS = Token.level("media.roundness",
            "How rounded a picture's corners are: 0 is square (see Corners).");
    public static final Token<Integer> MEDIA_LABEL_INSET = Token.px("media.labelInset",
            "How far in from a picture's top left corner the label saying what it is (GIF) sits.");
    public static final Token<Integer> MEDIA_LABEL_PAD_X = Token.px("media.labelPadX", "The label's room beside its text.");
    public static final Token<Integer> MEDIA_LABEL_PAD_Y = Token.px("media.labelPadY", "The label's room above and below its text.");
    public static final Token<Integer> MEDIA_LOADING = Token.rgb("media.loading",
            "What holds media's place while it loads, in its shape and size.");
    public static final Token<Float> MEDIA_LOADING_OPACITY = Token.opacity("media.loadingOpacity",
            "How solid the place held for loading media is.");

    // ---- the input bar's buttons and the shade behind "more" ----
    public static final Token<Integer> BAR_BUTTON_WIDTH = Token.px("bar.buttonWidth", "Width of a button in the input bar.");
    public static final Token<Integer> BAR_BUTTON_HEIGHT = Token.px("bar.buttonHeight", "Height of a button in the input bar.");
    public static final Token<Integer> BAR_LABEL_PAD = Token.px("bar.labelPad",
            "Each side of a button's label, where buttons show labels instead of icons.");
    public static final Token<Integer> INPUT_MIN_WIDTH = Token.px("bar.inputMinWidth",
            "The narrowest the text box gets: buttons that would make it narrower move to the shade.");
    public static final Token<Integer> SHADE_COLUMNS = Token.level("shade.columns", "Buttons in one row of the shade.");
    public static final Token<Integer> SHADE_MAX_ROWS = Token.level("shade.maxRows", "Rows the shade shows before it scrolls.");
    public static final Token<Integer> SHADE_TILE_WIDTH = Token.px("shade.tileWidth", "Width of a button in the shade.");
    public static final Token<Integer> SHADE_TILE_HEIGHT = Token.px("shade.tileHeight", "Height of a button in the shade.");
    public static final Token<Integer> SHADE_PAD = Token.px("shade.pad", "Between the shade's edge and what is in it.");
    public static final Token<Integer> SHADE_GAP = Token.px("shade.gap", "Between the shade's buttons.");
    public static final Token<Integer> SHADE_HEADER = Token.px("shade.header", "Height of the shade's title row.");
    public static final Token<Integer> EDIT_BADGE = Token.px("edit.badge", "Size of the + and − marks on buttons while arranging them.");
    public static final Token<Integer> CHROME_PANEL = Token.rgb("chrome.panel", "Popups and the shade.");
    public static final Token<Float> CHROME_PANEL_OPACITY = Token.opacity("chrome.panelOpacity", "How solid popups and the shade are.");
    public static final Token<Integer> CHROME_EDGE = Token.rgb("chrome.edge", "The line around popups and the shade.");
    public static final Token<Integer> CHROME_TILE = Token.rgb("chrome.tile", "A button in the shade.");
    public static final Token<Integer> CHROME_TILE_HOVER = Token.rgb("chrome.tileHover", "A button in the shade under the mouse.");
    public static final Token<Float> CHROME_HOVER_WASH = Token.opacity("chrome.hoverWash",
            "How much white lights up a bar button under the mouse.");
    public static final Token<Integer> CHROME_ICON = Token.rgb("chrome.icon", "A button's icon.");
    public static final Token<Integer> CHROME_ICON_HOVER = Token.rgb("chrome.iconHover", "A button's icon under the mouse.");
    public static final Token<Integer> CHROME_ICON_OFF = Token.rgb("chrome.iconOff", "The icon of a button that cannot be used here.");
    public static final Token<Integer> CHROME_ICON_ACTIVE = Token.rgb("chrome.iconActive",
            "The icon of a button whose action runs now (recording, say).");
    public static final Token<Integer> CHROME_TEXT = Token.rgb("chrome.text", "Titles and labels in popups.");
    public static final Token<Integer> CHROME_MUTED = Token.rgb("chrome.muted", "Hints and quiet labels in popups.");
    public static final Token<Integer> CHROME_ADD = Token.rgb("chrome.add", "The + on a button that can go into the bar.");
    public static final Token<Integer> CHROME_REMOVE = Token.rgb("chrome.remove", "The − on a button that can leave the bar.");
    public static final Token<Integer> CHROME_BADGE_MARK = Token.rgb("chrome.badgeMark", "The + or − inside its badge.");

    // ---- motion ----
    public static final Token<Float> SPEED = Token.scale("motion.speed", "How fast everything moves: 1 is as designed.");
    public static final Token<Float> BOUNCE = Token.share("motion.bounce",
            "How far a new message swings past its place: 0 none, 1 the most.");
    public static final Token<Curve> PLACE = Token.curve("motion.place",
            "How a message's place opens and closes as it arrives or goes.");
    public static final Token<Curve> FADE = Token.curve("motion.fade", "How a message fades in and out.");
    public static final Token<Curve> ENTER = Token.curve("motion.enter", "How a new message moves into its place.");
    public static final Token<Curve> EXIT = Token.curve("motion.exit",
            "How a message timing out of the closed chat fades and moves away.");
    public static final Token<Curve> OPEN = Token.curve("motion.open", "How the chat slides as it opens and closes.");
    public static final Token<Float> OPEN_SLIDE = Token.distance("motion.openSlide",
            "How far the chat slides down as it opens; 0 keeps the game's place.");
    public static final Token<Curve> SCROLL = Token.curve("motion.scroll", "How the chat glides when scrolled.");
    public static final Token<Boolean> GROW_IN = Token.flag("motion.growIn",
            "Whether a new message opens its place from nothing, so older ones glide up.");

    private DesignTokens() {
    }
}
