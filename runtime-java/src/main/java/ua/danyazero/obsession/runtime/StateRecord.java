package ua.danyazero.obsession.runtime;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public record StateRecord(int ref, Map<String, Object> state, Map<String, Object> props) {

    public StateRecord {
        state = Collections.unmodifiableMap(new LinkedHashMap<>(state));
        props = Collections.unmodifiableMap(new LinkedHashMap<>(props));
    }
}
