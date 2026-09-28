package ua.danyazero.obsession.api.style;

public interface MatchCases<E extends Enum<E>> {

    @CssCase
    MatchCases<E> on(E constant, Style style);

    @CssCase
    MatchCases<E> on(E first, E second, Style style);

    @CssCase
    MatchCases<E> on(E first, E second, E third, Style style);

    @CssOtherwise
    MatchCases<E> otherwise(Style style);
}
