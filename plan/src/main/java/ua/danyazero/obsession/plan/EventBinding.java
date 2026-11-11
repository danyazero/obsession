package ua.danyazero.obsession.plan;

import ua.danyazero.obsession.blueprint.expression.EventAttribute;

public record EventBinding(EventAttribute event) implements Binding {

    public boolean delegated() {
        return event.delegated();
    }
}
