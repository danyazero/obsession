package ua.danyazero.obsession.api.action;

@FunctionalInterface
public interface ServerHandler<A> extends UnaryHandler<A>, ServerSide {
    @Override
    void accept(A first);
}
