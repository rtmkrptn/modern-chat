package dev.rtmkrptn.modernchat.config;

/**
 * A button of the player's own in the input bar: it sends a command or message, or types a
 * template into the input box. Saved in the config as it is.
 */
public final class CustomButton {
    /** Stable, unique: "custom:" and a number. The layout and shortcuts refer to it. */
    public String id = "";
    /** Its name in the shade and on hover. */
    public String label = "";
    /** What the button shows: one or two characters, an emoji too. */
    public String icon = "";
    /** The command ("/home") or text it uses. */
    public String text = "";
    /** True: sends {@link #text} at once. False: types it into the input box to finish. */
    public boolean send = true;
    /** Which of Modern Chat's game keys for own buttons it has (see CustomActions), or -1 for none. */
    public int gameKey = -1;
}
