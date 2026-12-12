package dev.rtmkrptn.modernchat.design;

import org.jspecify.annotations.Nullable;

/** The Chat style setting: which design system draws the chat (see {@link Design}). */
public enum Look {
    CLASSIC("style.classic"), MODERN("style.modern"), MESSENGER("style.messenger");

    public final String label;

    Look(String label) {
        this.label = label;
    }

    public Look next() {
        return values()[(ordinal() + 1) % values().length];
    }

    public static Look parse(@Nullable String value) {
        if (value != null) {
            for (Look look : values()) {
                if (look.name().equalsIgnoreCase(value.trim())) return look;
            }
        }
        return MODERN;
    }
}
