package ua.danyazero.obsession.generator.js;

import ua.danyazero.obsession.blueprint.ListStage;
import ua.danyazero.obsession.blueprint.RefFacet;
import ua.danyazero.obsession.blueprint.VariableKind;
import ua.danyazero.obsession.blueprint.expression.*;
import ua.danyazero.obsession.generator.names.JsNames;
import ua.danyazero.obsession.plan.LocalPlan;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

final class JsLists {

    private final JsExpressions expressions;
    private final Set<String> nullable = new HashSet<>();

    JsLists(JsExpressions expressions) {
        this.expressions = expressions;
    }

    void declare(LocalPlan local) {
        if (local.isNullableList()) {
            nullable.add(local.name());
        } else {
            nullable.remove(local.name());
        }
    }

    String source(Expression list) {
        return field(list).orElseGet(() -> expressions.value(list));
    }

    String list(Expression list) {
        var js = new JsWriter();
        list(js, list);

        return js.text();
    }

    void query(JsWriter js, ListQuery query) {
        js.write(expressions.runtime(RuntimeName.QUERY) + "(");
        list(js, query.root());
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
            case BYTE, SHORT, LONG -> throw notASum(sum);
        };
        js.write(expressions.runtime(helper) + "(");
        list(js, sum.list());
        js.write(", (" + JsNames.local(sum.item().name()) + ") => ");
        expressions.value(js, sum.value());
        js.write(")");
    }

    void size(JsWriter js, ListSize size) {
        var list = size.list();
        if (isNeverNull(list)) {
            expressions.value(js, list);
            js.write(".length");
            return;
        }

        var field = field(list);
        if (field.isPresent()) {
            js.write(field.get() + ".length");
            return;
        }

        js.write("(");
        expressions.value(js, list);
        js.write(" ?? []).length");
    }

    private void list(JsWriter js, Expression list) {
        if (isNeverNull(list)) {
            expressions.value(js, list);
            return;
        }

        var field = field(list);
        if (field.isPresent()) {
            js.write(field.get());
            return;
        }

        expressions.value(js, list);
        js.write(" ?? []");
    }

    private void stage(JsWriter js, ListStage listStage) {
        switch (listStage) {
            case ListStage.Where where -> {
                js.write(expressions.runtime(RuntimeName.WHERE) + "((" + JsNames.local(where.item().name()) + ") => ");
                expressions.value(js, where.predicate());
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
        var owner = owner(of);
        if (path.isEmpty() || owner.isEmpty()) return Optional.empty();

        return Optional.of(expressions.runtime(RuntimeName.FIELD) + "(" + owner.get() + ", " + String.join(", ", path) + ")");
    }

    private Optional<String> owner(Expression of) {
        return switch (of) {
            case RefRead read when read.facet() == RefFacet.VALUE -> Optional.of(expressions.value(read.ref()));
            case VariableExpression variable when variable.kind() == VariableKind.STATE ->
                    Optional.of(expressions.runtime(RuntimeName.STATE_OWNER) + "(" + JsNames.state(variable.name()) + ")");
            default -> Optional.empty();
        };
    }

    private boolean isNeverNull(Expression list) {
        return list instanceof ListQuery
               || list instanceof VariableExpression variable
                  && (variable.kind() == VariableKind.STATE || variable.kind() == VariableKind.DERIVED && !nullable.contains(variable.name()));
    }

    private static IllegalArgumentException notASum(ListSum sum) {
        return new IllegalArgumentException("A list sums an int or a double, and the runtime has no helper to sum a " + sum.type().keyword() + ": " + sum);
    }
}
