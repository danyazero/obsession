package ua.danyazero.obsession.generator.js;

import ua.danyazero.obsession.blueprint.expression.Expression;

record Binding(
        RuntimeName helper,
        String arguments,
        Expression value
) {

    String invocation(Imports imports, JsExpressions expressions) {
        return imports.runtime(helper) + "(" + arguments + expressions.value(value) + ")";
    }
}
