package ua.danyazero.obsession.api.query;

@FunctionalInterface
public interface QueryCall<A, T> {
    T get(A first) throws Exception;
}
