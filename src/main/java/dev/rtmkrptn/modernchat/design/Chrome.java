package dev.rtmkrptn.modernchat.design;

/**
 * Tokens of Modern Chat's own controls around the chat: the input bar, icon buttons, the slim scroll
 * bar, command suggestions, the emoji, GIF and clipboard popups, text selection. Classic keeps
 * vanilla's input bar and scroll bar ({@link DesignSystem#ownChrome()}); the popups look the same
 * in every style. ARGB.
 */
public final class Chrome {
    // ---- surfaces ----
    public static final int PANEL = 0xF2161A20;
    /** The input bar and suggestion list: a touch more see-through than the popups. */
    public static final int BAR = 0xF0161A20;
    public static final int BORDER = 0xFF3A404C;
    public static final int FIELD = 0xFF0E1115;
    public static final int CARD = 0xFF1C2028;
    public static final int TILE = 0xFF20252D;
    public static final int HOVER = 0xFF2A303A;
    public static final int HOVER_WASH = 0x40FFFFFF;

    // ---- text and icons ----
    public static final int TEXT = 0xFFFFFFFF;
    public static final int TEXT_SOFT = 0xFFE6E9EE;
    public static final int TEXT_DIM = 0xFFD0D6E0;
    public static final int MUTED = 0xFF8A93A3;
    public static final int PLACEHOLDER = 0xFF6B7380;
    public static final int ICON = 0xFFAAB2BF;
    public static final int ICON_DISABLED = 0xFF555B66;
    public static final int LOADING = 0xFFB0B8C4;
    public static final int LOADING_TILE = 0x40808080;

    // ---- accents ----
    public static final int FOCUS = 0xFF5B8CFF;
    public static final int LINK = 0xFF7FA6FF;
    public static final int DANGER = 0xFFFF6B6B;
    public static final int ERROR = 0xFFFF8A80;
    public static final int SCROLL_THUMB = 0x998A93A3;
    /** The scroll bar while new messages wait below. */
    public static final int SCROLL_NEW = 0xDD5B8CFF;
    public static final int SUGGESTION = 0xFF262B34;
    public static final int SUGGESTION_SELECTED = 0xFF2D4E86;
    /** Selected chat text: opaque, bright and saturated, so it stands out on blue bubbles too. */
    public static final int SELECTION = 0xFF3B82F6;
    /** The "copied" toast (RGB; its opacity follows its fade). */
    public static final int TOAST_RGB = 0x2B5278;

    // ---- vanilla, for Classic ----
    public static final int VANILLA_SUGGESTIONS = 0xF0101010;
    public static final int VANILLA_SUGGESTIONS_EDGE = 0xFF5A5A5A;

    private Chrome() {
    }
}
