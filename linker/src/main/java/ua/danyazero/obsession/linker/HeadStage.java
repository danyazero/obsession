package ua.danyazero.obsession.linker;

import ua.danyazero.obsession.blueprint.ComponentUnit;
import ua.danyazero.obsession.blueprint.Unit;
import ua.danyazero.obsession.blueprint.UnitLookup;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.diagnostics.Frame;
import ua.danyazero.obsession.blueprint.expression.ComponentReference;
import ua.danyazero.obsession.blueprint.expression.ConditionExpression;
import ua.danyazero.obsession.blueprint.expression.EachNode;
import ua.danyazero.obsession.blueprint.expression.ElementNode;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.IfStatement;
import ua.danyazero.obsession.linker.closure.Closure;
import ua.danyazero.obsession.linker.closure.ClosureStage;
import ua.danyazero.obsession.linker.diagnostics.Diagnostics;

import java.util.ArrayList;
import java.util.List;

public final class HeadStage {

    private HeadStage() { }

    public static void check(Unit root, UnitLookup source, Diagnostics diagnostics) {
        if (!(root instanceof ComponentUnit(var page)) || !page.isPage() || page.head() == null) return;

        var heads = ClosureStage.ofView(root, page.head(), source, diagnostics);
        if (!CycleStage.check(heads, diagnostics)) return;

        var titles = titlesOf(root, page.head(), heads);
        var count = titles.size() + (page.page().title().isEmpty() ? 0 : 1);
        if (count > 1) {
            diagnostics.error(ErrorCode.PAGE_TITLE_DUPLICATE, List.of(page.qualifiedName(), String.valueOf(count)), titles);
        }
    }

    private static List<Frame> titlesOf(Unit owner, Expression node, Closure heads) {
        return switch (node) {
            case null -> List.of();
            case ElementNode element when element.tag().equals("title") ->
                    List.of(Units.frameOf(owner, element.position()));
            case ConditionExpression condition -> most(titlesOf(owner, condition.left(), heads), titlesOf(owner, condition.right(), heads));
            case IfStatement statement -> most(titlesOf(owner, statement.then(), heads), titlesOf(owner, statement.otherwise(), heads));
            case EachNode each -> twice(titlesOf(owner, each.body(), heads));
            case ComponentReference reference -> concat(childrenTitles(owner, reference, heads), viewTitles(reference, heads));
            default -> childrenTitles(owner, node, heads);
        };
    }

    private static List<Frame> viewTitles(ComponentReference reference, Closure heads) {
        var unit = heads.units().get(reference.qualifiedName());

        return unit == null ? List.of() : titlesOf(unit, Units.viewOf(unit), heads);
    }

    private static List<Frame> childrenTitles(Unit owner, Expression node, Closure heads) {
        var titles = new ArrayList<Frame>();
        for (var child : Children.of(node)) {
            titles.addAll(titlesOf(owner, child, heads));
        }

        return titles;
    }

    private static List<Frame> most(List<Frame> left, List<Frame> right) {
        return left.size() >= right.size() ? left : right;
    }

    private static List<Frame> twice(List<Frame> titles) {
        return concat(titles, titles);
    }

    private static List<Frame> concat(List<Frame> first, List<Frame> second) {
        var titles = new ArrayList<>(first);
        titles.addAll(second);

        return titles;
    }
}
