package ua.danyazero.obsession.generator.names;

import ua.danyazero.obsession.plan.*;

import java.util.ArrayList;
import java.util.List;

public final class UnitNames {

    private UnitNames() {
    }

    public static List<NamedUnit> of(String hash, UnitPlan component) {
        if (component.kind() != UnitKind.COMPONENT) {
            throw new IllegalArgumentException("Names start at the unit of a component, but the unit of " + component.owner() + " is " + component.kind());
        }

        var units = new ArrayList<NamedUnit>();
        unit(UnitName.of(hash), component, units);

        return List.copyOf(units);
    }

    private static void unit(UnitName name, UnitPlan plan, List<NamedUnit> units) {
        units.add(new NamedUnit(name, plan));
        nodes(name, plan.roots(), units);

    }

    private static void nodes(UnitName name, List<PlanNode> nodes, List<NamedUnit> units) {
        for (var node : nodes) {
            switch (node) {
                case ElementPlan element -> nodes(name, element.children(), units);
                case ComponentPlan child -> arguments(name, child.arguments(), units);
                case RowComponent row -> arguments(name, row.arguments(), units);
                case ListPlan list -> lists(list, name, units);
                case ShowPlan show -> show(show, name, units);
                default -> {
                }
            }
        }
    }

    private static void arguments(UnitName name, List<ArgumentPlan> arguments, List<NamedUnit> units) {
        for (var argument : arguments) {
            if (!(argument instanceof ViewArgument view)) continue;

            for (var content : view.contents()) {
                if (content instanceof FragmentContent fragment) {
                    unit(name.slot(fragment.id()), fragment.unit(), units);
                }
            }
        }
    }

    private static void lists(ListPlan list, UnitName name, List<NamedUnit> units) {
        if (list.row().roots().getFirst() instanceof RowComponent component) {
            arguments(name.row(list.id()), component.arguments(), units);
        } else {
            unit(name.row(list.id()), list.row(), units);
        }
        if (list.hasEmpty()) unit(name.empty(list.id()), list.empty(), units);
    }

    private static void show(ShowPlan show, UnitName name, List<NamedUnit> units) {
        branch(name.whenTrue(show.id()), show.whenTrue(), units);
        branch(name.whenFalse(show.id()), show.whenFalse(), units);
    }

    private static void branch(UnitName name, UnitPlan branch, List<NamedUnit> units) {
        if (!branch.roots().isEmpty()) {
            unit(name, branch, units);
        }
    }

}
