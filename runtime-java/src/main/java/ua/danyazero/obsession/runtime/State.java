package ua.danyazero.obsession.runtime;

import java.util.LinkedHashMap;
import java.util.Map;

public final class State {

    private final Map<String, Object> state = new LinkedHashMap<>();
    private final Map<String, Object> props = new LinkedHashMap<>();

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

    StateRecord record(int ref) {
        return new StateRecord(ref, state, props);
    }

    boolean isEmpty() {
        return state.isEmpty() && props.isEmpty();
    }
}
