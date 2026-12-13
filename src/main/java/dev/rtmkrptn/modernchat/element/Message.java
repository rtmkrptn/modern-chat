package dev.rtmkrptn.modernchat.element;

import org.jspecify.annotations.Nullable;

/**
 * A chat message as the feed hands it to a design system: what it is, never how it looks.
 *
 * @param role   who it is from
 * @param sender the player, if it is from one
 * @param run    its place in a run of messages, if the feed knows its sender's runs
 * @param timing when it arrived, if known
 * @param bare   its media is shown as it is, with nothing behind it (a round video)
 * @param alone  it is nothing but one picture or video, with no words around it
 * @param shape  its text as laid out, once it has been
 * @param scene  where it is shown
 */
public record Message(Role role, @Nullable Sender sender, @Nullable Run run, @Nullable Timing timing, boolean bare,
                      boolean alone, @Nullable Shape shape, Scene scene) {
    public boolean own() {
        return role == Role.OWN;
    }

    public boolean joinedAbove() {
        return run != null && run.joinedAbove();
    }

    public boolean joinedBelow() {
        return run != null && run.joinedBelow();
    }
}
