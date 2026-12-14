package ua.danyazero.obsession.runtime;

import java.util.Objects;

public sealed interface RunResult {

    RunResult NONE = new None();

    record None() implements RunResult { }

    record Value(Object value) implements RunResult { }

    record Written(String key, Object value) implements RunResult {

        public Written {
            Objects.requireNonNull(key, "key");
        }
    }
}
