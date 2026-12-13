package dev.rtmkrptn.modernchat.module.input;

import java.text.BreakIterator;

/**
 * What a reader sees as one character (a letter, or an emoji made of several code points joined
 * together), for a button's icon.
 */
final class Glyphs {
    private Glyphs() {
    }

    /** The last character a reader sees in {@code text}, or "" if there is none. */
    static String last(String text) {
        if (text.isEmpty()) return text;
        BreakIterator it = BreakIterator.getCharacterInstance();
        it.setText(text);
        return text.substring(it.preceding(text.length()));
    }

    /** The first character a reader sees in {@code text}, or "" if there is none. */
    static String first(String text) {
        if (text.isEmpty()) return text;
        BreakIterator it = BreakIterator.getCharacterInstance();
        it.setText(text);
        return text.substring(0, it.next());
    }
}
