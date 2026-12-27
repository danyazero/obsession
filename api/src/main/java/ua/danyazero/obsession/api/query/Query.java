package ua.danyazero.obsession.api.query;

import ua.danyazero.obsession.api.action.CallStatus;

import java.util.function.BooleanSupplier;

public sealed interface Query<T> extends CallStatus permits ServerQuery {

    static <A, T> Query<T> of(QueryCall<A, T> call) {
        return new ServerQuery<>();
    }

    static <A, B, T> Query<T> of(BiQueryCall<A, B, T> call) {
        return new ServerQuery<>();
    }

    static <A, B, C, T> Query<T> of(TriQueryCall<A, B, C, T> call) {
        return new ServerQuery<>();
    }

    Query<T> debounce(String pause);

    Query<T> enabled(BooleanSupplier condition);

    T data();

    void refetch();
}
