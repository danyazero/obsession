package ua.danyazero.obsession.api.style;

@FunctionalInterface
public interface Match<E extends Enum<E>> {
    void cases(MatchCases<E> m);
}
