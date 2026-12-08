package ua.danyazero.obsession.plan;

import ua.danyazero.obsession.blueprint.expression.Expression;

public record LocalPlan(String name, String type, Expression value) {

    private static final String REACTIVE_LIST = "ua.danyazero.obsession.api.list.ReactiveList";

    public boolean isList() {
        var generic = type.indexOf('<');

        return (generic < 0 ? type : type.substring(0, generic)).equals(REACTIVE_LIST);
    }
}
