package ua.danyazero.obsession.api.style;

import java.util.Locale;

public interface Keyword extends CssValue {

    @Override
    default String css() {
        return ((Enum<?>) this).name().toLowerCase(Locale.ROOT).replace('_', '-');
    }
}
