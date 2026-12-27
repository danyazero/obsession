package ua.danyazero.obsession.runtime;

import ua.danyazero.obsession.api.query.QueryResult;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public record StateRecord(
        int ref,
        Map<String, Object> state,
        Map<String, Object> props,
        Map<String, QueryResult<?>> queries
) {

    public StateRecord {
        state = Collections.unmodifiableMap(new LinkedHashMap<>(state));
        props = Collections.unmodifiableMap(new LinkedHashMap<>(props));
        queries = Collections.unmodifiableMap(new LinkedHashMap<>(queries));
    }
}
