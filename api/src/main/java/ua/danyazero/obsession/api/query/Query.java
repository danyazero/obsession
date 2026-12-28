package ua.danyazero.obsession.api.query;

import ua.danyazero.obsession.blueprint.QueryStepKind;
import ua.danyazero.obsession.blueprint.QueryUseKind;
import ua.danyazero.obsession.api.action.CallStatus;

import java.util.function.BooleanSupplier;

public sealed interface Query<T> extends CallStatus permits ServerQuery {

    @QueryStep(QueryStepKind.OF)
    static <A, T> Query<T> of(QueryCall<A, T> call) {
        return new ServerQuery<>();
    }

    @QueryStep(QueryStepKind.OF)
    static <A, B, T> Query<T> of(BiQueryCall<A, B, T> call) {
        return new ServerQuery<>();
    }

    @QueryStep(QueryStepKind.OF)
    static <A, B, C, T> Query<T> of(TriQueryCall<A, B, C, T> call) {
        return new ServerQuery<>();
    }

    @QueryStep(QueryStepKind.DEBOUNCE)
    Query<T> debounce(String pause);

    @QueryStep(QueryStepKind.ENABLED)
    Query<T> enabled(BooleanSupplier condition);

    @QueryUse(QueryUseKind.DATA)
    T data();

    @QueryUse(QueryUseKind.REFETCH)
    void refetch();
}
