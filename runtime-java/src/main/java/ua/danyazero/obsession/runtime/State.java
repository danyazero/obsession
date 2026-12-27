package ua.danyazero.obsession.runtime;

import ua.danyazero.obsession.api.query.Query;
import ua.danyazero.obsession.api.query.QueryResult;
import ua.danyazero.obsession.api.query.ServerQuery;

import java.util.LinkedHashMap;
import java.util.Map;

public final class State {

    private final Map<String, Object> state = new LinkedHashMap<>();
    private final Map<String, Object> props = new LinkedHashMap<>();
    private final Map<String, QueryResult<?>> queries = new LinkedHashMap<>();

    State() { }

    public void state(String name, Object value) {
        if (state.containsKey(name)) {
            throw new IllegalArgumentException("The state already has the field '" + name + "'");
        }
        state.put(name, value);
    }

    public void prop(String name, Object value) {
        if (props.containsKey(name)) {
            throw new IllegalArgumentException("The prop already has the field '" + name + "'");
        }
        props.put(name, value);
    }

    public void query(String name, Query<?> query) {
        if (queries.containsKey(name)) {
            throw new IllegalArgumentException("The queries already have the field '" + name + "'");
        }
        queries.put(name, ((ServerQuery<?>) query).result());
    }

    StateRecord record(int ref) {
        return new StateRecord(ref, state, props, queries);
    }

    boolean isEmpty() {
        return state.isEmpty() && props.isEmpty()
               && queries.values().stream().allMatch(QueryResult.Skipped.class::isInstance);
    }
}
