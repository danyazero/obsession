package ua.danyazero.obsession.api.style;

public sealed interface LengthOrAuto extends CssValue permits Length, Auto {
}
