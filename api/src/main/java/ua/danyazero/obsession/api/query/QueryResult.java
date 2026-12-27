package ua.danyazero.obsession.api.query;

import java.util.Objects;
import java.util.UUID;

public sealed interface QueryResult<T> {

    record Value<T>(T value) implements QueryResult<T> { }

    record Failure<T>(UUID incident, Exception exception) implements QueryResult<T> {

        public Failure {
            Objects.requireNonNull(incident, "incident");
            Objects.requireNonNull(exception, "exception");
        }
    }

    record Skipped<T>() implements QueryResult<T> { }
}
