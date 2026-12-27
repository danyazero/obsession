package ua.danyazero.obsession.runtime;

import ua.danyazero.obsession.api.action.ErrorDetails;
import ua.danyazero.obsession.api.query.QueryResult;

import java.io.IOException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

final class QueryRecord {

    private static final System.Logger LOGGER = System.getLogger(RenderContext.class.getName());

    private QueryRecord() { }

    static Map<String, Object> of(Map<String, QueryResult<?>> results, StateCodec codec) {
        var records = new LinkedHashMap<String, Object>();
        results.forEach((name, result) -> {
            switch (result) {
                case QueryResult.Value<?>(var value) -> records.put(name, Collections.singletonMap("value", value));
                case QueryResult.Failure<?> failure -> records.put(name, Map.of("error", error(failure, codec)));
                case QueryResult.Skipped<?> ignored -> { }
            }
        });

        return records;
    }

    private static Map<String, Object> error(QueryResult.Failure<?> failure, StateCodec codec) {
        var error = FailureRecord.error(failure.incident(), failure.exception());
        if (failure.exception() instanceof ErrorDetails<?> source) {
            try {
                var details = source.details();
                FailureRecord.encode(details, codec);
                error.put("details", details);
            } catch (IOException | RuntimeException e) {
                LOGGER.log(System.Logger.Level.WARNING, "The state block has no details of incident " + failure.incident() + ", because they cannot be written", e);
            }
        }

        return error;
    }
}
