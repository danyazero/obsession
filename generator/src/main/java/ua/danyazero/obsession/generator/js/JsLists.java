package ua.danyazero.obsession.generator.js;

import ua.danyazero.obsession.blueprint.ListStage;
import ua.danyazero.obsession.blueprint.RefFacet;
import ua.danyazero.obsession.blueprint.VariableKind;
import ua.danyazero.obsession.blueprint.expression.*;
import ua.danyazero.obsession.generator.names.JsNames;

import java.util.ArrayList;
import java.util.Optional;

final class JsLists {

    private final JsExpressions expressions;

    JsLists(JsExpressions expressions) {
        this.expressions = expressions;
    }

    String source(Expression list) {
        var js = new JsWriter();
        source(js, list);

        return js.text();
    }

    private void source(JsWriter js, Expression list) {
        if (list instanceof NonNull(var checked)) {
            js.write(expressions.runtime(RuntimeName.NON_NULL) + "(");
            source(js, checked);
            js.write(")");
            return;
        }

        field(list).ifPresentOrElse(js::write, () -> expressions.value(js, list));
    }

    void query(JsWriter js, ListQuery query) {
        js.write(expressions.runtime(RuntimeName.QUERY) + "(");
        source(js, query.root());
        js.write(", [");
        for (int i = 0; i < query.stages().size(); i++) {
            if (i > 0) js.write(", ");
            stage(js, query.stages().get(i));
        }
        js.write("])");
    }

    void sum(JsWriter js, ListSum sum) {
        var helper = switch (sum.type()) {
            case INT -> RuntimeName.SUM_OF_INT;
            case DOUBLE -> RuntimeName.SUM_OF_DOUBLE;
            case BYTE, SHORT, LONG, FLOAT -> throw notASum(sum);
        };
        js.write(expressions.runtime(helper) + "(");
        source(js, sum.list());
        js.write(", (" + JsNames.local(sum.item().name()) + ") => ");
        expressions.arrowBody(js, sum.value());
        js.write(")");
    }

    void size(JsWriter js, ListSize size) {
        source(js, size.list());
        js.write(".length");
    }

    private void stage(JsWriter js, ListStage listStage) {
        switch (listStage) {
            case ListStage.Where where -> {
                js.write(expressions.runtime(RuntimeName.WHERE) + "((" + JsNames.local(where.item().name()) + ") => ");
                expressions.arrowBody(js, where.predicate());
                js.write(")");
            }
            case ListStage.SortedBy sorted -> js.write(expressions.runtime(RuntimeName.SORTED_BY) + "(" + JsWriter.string(sorted.field()) + ")");
            case ListStage.Reversed ignored -> js.write(expressions.runtime(RuntimeName.REVERSED));
        }
    }

    private Optional<String> field(Expression list) {
        var path = new ArrayList<String>();
        var of = list.unchecked();
        while (of instanceof MemberExpression member) {
            path.addFirst(JsWriter.string(member.member()));
            of = member.of().unchecked();
        }
        if (path.isEmpty()) return Optional.empty();

        return owner(of).map(it -> expressions.runtime(RuntimeName.FIELD) + "(" + it + ", " + String.join(", ", path) + ")");
    }

    private Optional<String> owner(Expression of) {
        return switch (of) {
            case RefRead read when read.facet() == RefFacet.VALUE -> Optional.of(expressions.value(read.ref()));
            case VariableExpression variable when variable.kind() == VariableKind.STATE ->
                    Optional.of(expressions.runtime(RuntimeName.STATE_OWNER) + "(" + JsNames.state(variable.name()) + ")");
            case QueryData data -> Optional.of(expressions.runtime(RuntimeName.STATE_OWNER) + "(" + JsNames.query(data.query()) + ".data)");
            default -> Optional.empty();
        };
    }

    private static IllegalArgumentException notASum(ListSum sum) {
        return new IllegalArgumentException("A list sums an int or a double, and the runtime has no helper to sum a " + sum.type().keyword() + ": " + sum);
    }
}
