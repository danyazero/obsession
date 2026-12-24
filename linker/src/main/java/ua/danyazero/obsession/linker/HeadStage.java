package ua.danyazero.obsession.linker;

import ua.danyazero.obsession.blueprint.ComponentUnit;
import ua.danyazero.obsession.blueprint.LiteralKind;
import ua.danyazero.obsession.blueprint.Unit;
import ua.danyazero.obsession.blueprint.UnitLookup;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.diagnostics.Frame;
import ua.danyazero.obsession.blueprint.expression.ComponentReference;
import ua.danyazero.obsession.blueprint.expression.ConditionExpression;
import ua.danyazero.obsession.blueprint.expression.EachNode;
import ua.danyazero.obsession.blueprint.expression.ElementNode;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.HeadNode;
import ua.danyazero.obsession.blueprint.expression.IfStatement;
import ua.danyazero.obsession.blueprint.expression.LetExpression;
import ua.danyazero.obsession.blueprint.expression.LiteralExpression;
import ua.danyazero.obsession.blueprint.expression.TextNode;
import ua.danyazero.obsession.linker.closure.Closure;
import ua.danyazero.obsession.linker.closure.ClosureStage;
import ua.danyazero.obsession.linker.diagnostics.Diagnostics;
import ua.danyazero.obsession.linker.inline.InlineStage;

import java.util.ArrayList;
import java.util.List;

public final class HeadStage {

    private HeadStage() { }

    public static Expression of(Unit root, UnitLookup source, Diagnostics diagnostics) {
        if (!(root instanceof ComponentUnit(var page)) || !page.isPage() || page.head() == null) return null;

        var heads = ClosureStage.ofView(root, page.head(), source, diagnostics);
        if (!CycleStage.check(heads, diagnostics)) return null;

        var titles = titlesOf(root, page.head(), heads);
        var count = titles.size() + (page.page().title().isEmpty() ? 0 : 1);
        if (count > 1) {
            diagnostics.error(ErrorCode.PAGE_TITLE_DUPLICATE, List.of(page.qualifiedName(), String.valueOf(count)), titles);
        }

        var head = InlineStage.ofView(root, page.head(), heads, diagnostics);
        reportUnsupported(page.qualifiedName(), head, diagnostics);

        return head;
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

    private static void reportUnsupported(String page, Expression node, Diagnostics diagnostics) {
        switch (node) {
            case HeadNode head -> head.children().forEach(it -> reportUnsupported(page, it, diagnostics));
            case ElementNode element -> element.children().forEach(it -> reportUnsupported(page, it, diagnostics));
            case ConditionExpression condition -> {
                reportUnsupported(page, condition.left(), diagnostics);
                reportUnsupported(page, condition.right(), diagnostics);
            }
            case LetExpression let -> reportUnsupported(page, let.body(), diagnostics);
            case TextNode ignored -> { }
            case ComponentReference ignored -> { }
            case LiteralExpression literal when literal.kind() == LiteralKind.NULL -> { }
            default -> diagnostics.error(ErrorCode.LINK_PLAN_UNSUPPORTED, List.of(page, node.getClass().getSimpleName()), List.of());
        }
    }
}
