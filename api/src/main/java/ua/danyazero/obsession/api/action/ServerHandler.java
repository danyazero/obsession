package ua.danyazero.obsession.api.action;

@FunctionalInterface
public interface ServerHandler<A> extends ServerSide {
    void accept(A first);
}
