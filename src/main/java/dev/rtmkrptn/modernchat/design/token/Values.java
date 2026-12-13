package dev.rtmkrptn.modernchat.design.token;

/** Where tokens get their values: a design system's table, with its theme on top. */
public interface Values {
    <T> T get(Token<T> token);

    default int px(Token<Integer> token) {
        return get(token);
    }

    default float number(Token<Float> token) {
        return get(token);
    }
}
