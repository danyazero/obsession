package ua.danyazero.obsession.generator.js;

import ua.danyazero.obsession.blueprint.ExpressionMapper;
import ua.danyazero.obsession.blueprint.QueryField;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.plan.*;

import java.util.ArrayList;
import java.util.List;

final class UnitExpressions {

    private UnitExpressions() { }

    static List<Expression> of(UnitPlan unit, List<QueryField> queries) {
        var found = new ArrayList<Expression>();
        for (var query : queries) {
            query.expressions().forEach(it -> expression(it, found));
        }
        unit(unit, found);

        return found;
    }

    static List<Expression> in(Expression expression) {
        var found = new ArrayList<Expression>();
        expression(expression, found);

        return found;
    }

    private static void unit(UnitPlan unit, List<Expression> found) {
        unit.locals().forEach(it -> expression(it.value(), found));
        unit.roots().forEach(it -> node(it, found));
    }

    private static void node(PlanNode node, List<Expression> found) {
        switch (node) {
            case BoundElement element -> {
                element.attributes().forEach(it -> expression(it, found));
                element.styles().forEach(it -> expression(it, found));
                element.events().forEach(it -> expression(it, found));
                expression(element.mount(), found);
                expression(element.text(), found);
                element.children().forEach(it -> node(it, found));
            }
            case PlainElement element -> element.children().forEach(it -> node(it, found));
            case ComponentPlan child -> arguments(child.arguments(), found);
            case RowComponent row -> arguments(row.arguments(), found);
            case ShowPlan show -> {
                expression(show.condition(), found);
                unit(show.whenTrue(), found);
                unit(show.whenFalse(), found);
            }
            case ListPlan list -> {
                expression(list.source(), found);
                unit(list.row(), found);
            }
            case BoundaryText text -> expression(text.value(), found);
            case SlotPlan ignored -> { }
            case StaticText ignored -> { }
        }
    }

    private static void arguments(List<ArgumentPlan> arguments, List<Expression> found) {
        for (var argument : arguments) {
            switch (argument) {
                case ValueArgument value -> expression(value.value(), found);
                case ViewArgument view -> view.contents().forEach(it -> content(it, found));
            }
        }
    }

    private static void content(ContentPlan content, List<Expression> found) {
        switch (content) {
            case TextContent text -> expression(text.value(), found);
            case FragmentContent fragment -> unit(fragment.unit(), found);
        }
    }

    private static void expression(Expression expression, List<Expression> found) {
        if (expression == null) return;

        found.add(expression);
        ExpressionMapper.map(expression, child -> {
            expression(child, found);
            return child;
        });
    }
}
