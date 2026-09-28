package ua.danyazero.obsession.api.action;

@FunctionalInterface
public interface ServerHandler<A> extends Handler {
    void accept(A first);
}
