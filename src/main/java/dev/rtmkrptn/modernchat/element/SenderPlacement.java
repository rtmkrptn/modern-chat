package dev.rtmkrptn.modernchat.element;

/** Where a design system shows the sender's name in a message's text. */
public enum SenderPlacement {
    /** Before the text, on its first line. */
    INLINE,
    /** On a row of its own above the text. */
    ROW,
    /** Not at all (a run's later messages, your own bubbles). */
    NONE
}
