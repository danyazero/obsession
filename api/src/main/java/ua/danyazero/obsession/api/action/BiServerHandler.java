package ua.danyazero.obsession.api.action;

@FunctionalInterface
public interface BiServerHandler<A, B> extends Handler {
    void accept(A first, B second);
}
