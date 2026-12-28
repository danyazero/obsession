package ua.danyazero.obsession.runtime;

import ua.danyazero.obsession.api.action.ErrorDetails;
import ua.danyazero.obsession.api.query.Query;
import ua.danyazero.obsession.api.query.QueryResult;
import ua.danyazero.obsession.api.query.ServerQuery;

public final class QueryStatus {

    private QueryStatus() { }

    public static boolean isFailed(Query<?> query) {
        return failureOf(query) != null;
    }

    public static String errorOf(Query<?> query) {
        var failure = failureOf(query);

        return failure == null ? null : failure.getMessage();
    }

    public static boolean failedWith(Query<?> query, String exception) {
        var failure = failureOf(query);

        return failure != null && FailureRecord.types(failure).contains(exception);
    }

    @SuppressWarnings("unchecked")
    public static <D> D detailsOf(Query<?> query, String exception) {
        return failedWith(query, exception) && failureOf(query) instanceof ErrorDetails<?> source
                ? (D) source.details()
                : null;
    }

    private static Exception failureOf(Query<?> query) {
        return ((ServerQuery<?>) query).result() instanceof QueryResult.Failure<?> failure ? failure.exception() : null;
    }
}
