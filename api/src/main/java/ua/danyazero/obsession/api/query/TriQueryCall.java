package ua.danyazero.obsession.api.query;

@FunctionalInterface
public interface TriQueryCall<A, B, C, T> {
    T get(A first, B second, C third) throws Exception;
}
