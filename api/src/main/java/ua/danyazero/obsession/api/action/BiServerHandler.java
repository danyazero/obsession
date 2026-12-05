package ua.danyazero.obsession.api.action;

@FunctionalInterface
public interface BiServerHandler<A, B> extends ServerSide {
    void accept(A first, B second);
}
