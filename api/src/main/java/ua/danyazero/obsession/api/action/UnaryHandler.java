package ua.danyazero.obsession.api.action;

@FunctionalInterface
public interface UnaryHandler<A> extends Handler {
    void accept(A first);
}
