package ua.danyazero.obsession.generator.js;

import ua.danyazero.obsession.blueprint.ExpressionMapper;
import ua.danyazero.obsession.blueprint.QueryField;
import ua.danyazero.obsession.blueprint.StatusOwner;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.HandlerExpression;
import ua.danyazero.obsession.blueprint.expression.StatusExpression;
import ua.danyazero.obsession.plan.*;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

final class HandlerStatuses {

    private HandlerStatuses() { }

    static Set<String> of(UnitPlan unit, List<QueryField> queries) {
        var names = new LinkedHashSet<String>();
        for (var query : queries) {
            query.expressions().forEach(it -> expression(it, names));
        }
        unit(unit, names);

        return names;
    }

    private static void unit(UnitPlan unit, Set<String> names) {
        unit.locals().forEach(it -> expression(it.value(), names));
        unit.roots().forEach(it -> node(it, names));
    }

    private static void node(PlanNode node, Set<String> names) {
        switch (node) {
            case BoundElement element -> {
                element.attributes().forEach(it -> expression(it, names));
                element.styles().forEach(it -> expression(it, names));
                element.events().forEach(it -> expression(it, names));
                expression(element.mount(), names);
                expression(element.text(), names);
                element.children().forEach(it -> node(it, names));
            }
            case PlainElement element -> element.children().forEach(it -> node(it, names));
            case ComponentPlan child -> arguments(child.arguments(), names);
            case RowComponent row -> arguments(row.arguments(), names);
            case ShowPlan show -> {
                expression(show.condition(), names);
                unit(show.whenTrue(), names);
                unit(show.whenFalse(), names);
            }
            case ListPlan list -> {
                expression(list.source(), names);
                unit(list.row(), names);
            }
            case BoundaryText text -> expression(text.value(), names);
            case SlotPlan ignored -> { }
            case StaticText ignored -> { }
        }
    }

    private static void arguments(List<ArgumentPlan> arguments, Set<String> names) {
        for (var argument : arguments) {
            switch (argument) {
                case ValueArgument value -> expression(value.value(), names);
                case ViewArgument view -> view.contents().forEach(it -> content(it, names));
            }
        }
    }

    private static void content(ContentPlan content, Set<String> names) {
        switch (content) {
            case TextContent text -> expression(text.value(), names);
            case FragmentContent fragment -> unit(fragment.unit(), names);
        }
    }

    private static void expression(Expression expression, Set<String> names) {
        if (expression == null) return;

        switch (expression) {
            case StatusExpression status when status.owner().kind() == StatusOwner.Kind.HANDLER -> names.add(status.owner().name());
            case HandlerExpression handler when handler.name() != null && ServerRuns.has(handler) -> names.add(handler.name());
            default -> { }
        }
        ExpressionMapper.map(expression, child -> {
            expression(child, names);
            return child;
        });
    }
}
