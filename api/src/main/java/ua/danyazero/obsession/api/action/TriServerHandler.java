package ua.danyazero.obsession.api.action;

@FunctionalInterface
public interface TriServerHandler<A, B, C> extends ServerSide {
    void accept(A first, B second, C third);
}
