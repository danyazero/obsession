package ua.danyazero.obsession.api.query;

import java.util.function.BooleanSupplier;

final class ServerQuery<T> implements Query<T> {

    @Override
    public Query<T> debounce(String pause) {
        return this;
    }

    @Override
    public Query<T> enabled(BooleanSupplier condition) {
        return this;
    }

    @Override
    public T data() {
        throw new IllegalStateException("The query has no data yet. A query runs after the constructor and the loaders of its component, so they cannot read it");
    }

    @Override
    public void refetch() {
        throw new UnsupportedOperationException("A query runs again only in the browser");
    }
}
