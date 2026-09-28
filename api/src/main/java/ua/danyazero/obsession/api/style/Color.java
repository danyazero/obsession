package ua.danyazero.obsession.api.style;

public sealed interface Color extends CssValue permits CssText, NamedColor, CssWide {
}
