package ua.danyazero.obsession.api.query;

@FunctionalInterface
public interface BiQueryCall<A, B, T> {
    T get(A first, B second) throws Exception;
}
