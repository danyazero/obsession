package ua.danyazero.obsession.api.style;

import java.util.Locale;

/**
 * A CSS keyword enum. The text is derived from the constant, {@code SPACE_BETWEEN} is {@code space-between};
 * generated enums whose constants cannot be derived override {@link #css()}.
 */
public interface Keyword extends CssValue {

    @Override
    default String css() {
        return ((Enum<?>) this).name().toLowerCase(Locale.ROOT).replace('_', '-');
    }
}
