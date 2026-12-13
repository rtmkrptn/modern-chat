package dev.rtmkrptn.modernchat.element;

/**
 * Where messages are shown right now.
 *
 * @param chatOpen  the chat screen is open (not just the messages over the game)
 * @param chatWidth the chat area's width, chat-local
 * @param screenRight chat-local x of the screen's right edge, or null when messages keep to the chat
 *                    (not known, or the Appearance preview, where the settings cover the rest)
 */
public record Scene(boolean chatOpen, int chatWidth, @org.jspecify.annotations.Nullable Integer screenRight) {
}
