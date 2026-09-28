package ua.danyazero.obsession.api.style;

/**
 * The text of every value built by {@link Css}; implements every value type a {@code Css} function returns.
 */
record CssText(String css) implements Length, Color, FontFamily {
}
