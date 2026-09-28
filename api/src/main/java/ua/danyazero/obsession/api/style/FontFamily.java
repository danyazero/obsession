package ua.danyazero.obsession.api.style;

public sealed interface FontFamily extends CssValue permits CssText, GenericFamily, CssWide {
}
