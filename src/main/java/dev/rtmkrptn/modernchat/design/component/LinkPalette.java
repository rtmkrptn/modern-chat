package dev.rtmkrptn.modernchat.design.component;

/**
 * Colours of a link preview card in one design system.
 *
 * @param backgroundAlpha the card's opacity in chat, 0 to 255 (the hover popup is always opaque)
 */
public record LinkPalette(int background, int bar, int site, int title, int description, boolean rounded,
                          int backgroundAlpha, boolean boldTitle) {
}
