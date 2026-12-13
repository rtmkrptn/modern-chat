package dev.rtmkrptn.modernchat.design.token;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * A design system's token values as designed. A value is given outright, or worked out from other
 * tokens ({@link Builder#derive}), so it follows them when a theme changes them: a bubble's
 * padding made of spacing steps grows with the spacing scale.
 */
public final class TokenTable {
    private final Map<Token<?>, Function<Values, ?>> entries;

    private TokenTable(Map<Token<?>, Function<Values, ?>> entries) {
        this.entries = entries;
    }

    /** {@code token}'s value, worked out against {@code context} (which may override others). */
    public <T> T resolve(Token<T> token, Values context) {
        Function<Values, ?> value = entries.get(token);
        if (value == null) throw new IllegalArgumentException("No value for design token " + token.id());
        return token.type().cast(value.apply(context));
    }

    public boolean has(Token<?> token) {
        return entries.containsKey(token);
    }

    /** Every token this table gives a value. */
    public Set<Token<?>> tokens() {
        return Collections.unmodifiableSet(entries.keySet());
    }

    /** The values as designed, with nothing overridden. */
    public Values defaults() {
        return new Values() {
            @Override
            public <T> T get(Token<T> token) {
                return resolve(token, this);
            }
        };
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private final Map<Token<?>, Function<Values, ?>> entries = new IdentityHashMap<>();

        /** Starts from every value in {@code base}; later calls replace some of them. */
        public Builder from(TokenTable base) {
            entries.putAll(base.entries);
            return this;
        }

        public <T> Builder set(Token<T> token, T value) {
            entries.put(token, values -> value);
            return this;
        }

        /** A value worked out from other tokens, each time it is read. */
        public <T> Builder derive(Token<T> token, Function<Values, T> value) {
            entries.put(token, value);
            return this;
        }

        public TokenTable build() {
            return new TokenTable(new IdentityHashMap<>(entries));
        }
    }
}
