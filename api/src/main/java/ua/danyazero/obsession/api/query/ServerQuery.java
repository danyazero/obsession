package ua.danyazero.obsession.api.query;

import java.util.Objects;
import java.util.function.BooleanSupplier;

public final class ServerQuery<T> implements Query<T> {

    private QueryResult<T> result;

    ServerQuery() { }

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
        return switch (result()) {
            case QueryResult.Value<T>(var value) -> value;
            case QueryResult.Failure<T> ignored -> null;
            case QueryResult.Skipped<T> ignored -> null;
        };
    }

    @Override
    public void refetch() {
        throw new UnsupportedOperationException("A query runs again only in the browser");
    }

    public void finish(QueryResult<T> result) {
        this.result = Objects.requireNonNull(result, "result");
    }

    public QueryResult<T> result() {
        if (result == null) {
            throw new IllegalStateException("The query has no data yet. A query runs after the constructor and the loaders of its component, so they cannot read it");
        }

        return result;
    }
}
