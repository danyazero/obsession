package ua.danyazero.obsession.api.action;

@FunctionalInterface
public interface TriServerHandler<A, B, C> extends Handler {
    void accept(A first, B second, C third);
}
