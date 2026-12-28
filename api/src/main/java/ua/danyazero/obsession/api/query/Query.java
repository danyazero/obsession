package ua.danyazero.obsession.api.query;

import ua.danyazero.obsession.api.action.CallStatus;

import java.util.function.BooleanSupplier;

public sealed interface Query<T> extends CallStatus permits ServerQuery {

    @QueryStep(QueryStep.Kind.OF)
    static <A, T> Query<T> of(QueryCall<A, T> call) {
        return new ServerQuery<>();
    }

    @QueryStep(QueryStep.Kind.OF)
    static <A, B, T> Query<T> of(BiQueryCall<A, B, T> call) {
        return new ServerQuery<>();
    }

    @QueryStep(QueryStep.Kind.OF)
    static <A, B, C, T> Query<T> of(TriQueryCall<A, B, C, T> call) {
        return new ServerQuery<>();
    }

    @QueryStep(QueryStep.Kind.DEBOUNCE)
    Query<T> debounce(String pause);

    @QueryStep(QueryStep.Kind.ENABLED)
    Query<T> enabled(BooleanSupplier condition);

    T data();

    void refetch();
}
