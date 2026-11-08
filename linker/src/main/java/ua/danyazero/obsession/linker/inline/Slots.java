package ua.danyazero.obsession.linker.inline;

import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.SlotExpression;
import ua.danyazero.obsession.linker.Children;

import java.util.ArrayList;
import java.util.List;

final class Slots {

    private Slots() { }

    static List<SlotExpression> in(Expression view) {
        var found = new ArrayList<SlotExpression>();
        collect(view, found);

        return found;
    }

    private static void collect(Expression node, List<SlotExpression> found) {
        if (node instanceof SlotExpression slot) found.add(slot);

        for (var child : Children.of(node)) {
            collect(child, found);
        }
    }
}
