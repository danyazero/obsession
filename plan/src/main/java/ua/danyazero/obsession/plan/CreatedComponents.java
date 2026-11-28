package ua.danyazero.obsession.plan;

import java.util.*;

public final class CreatedComponents {

    private final Map<String, UnitPlan> components;
    private final Set<String> created = new TreeSet<>();

    private CreatedComponents(Map<String, UnitPlan> components) {
        this.components = components;
    }

    public static Set<String> of(Map<String, UnitPlan> components) {
        var walk = new CreatedComponents(components);
        for (var component : components.values()) {
            walk.unit(component, false);
        }

        return Collections.unmodifiableSet(walk.created);
    }

    private void unit(UnitPlan unit, boolean created) {
        var kind = unit.kind();
        nodes(unit.roots(), created || kind == UnitKind.ITEM || kind == UnitKind.EMPTY || kind == UnitKind.BRANCH);
    }

    private void nodes(List<PlanNode> nodes, boolean created) {
        for (var node : nodes) {
            switch (node) {
                case ElementPlan element -> nodes(element.children(), created);
                case ComponentPlan child -> child(child.qualifiedName(), child.arguments(), created);
                case RowComponent row -> child(row.qualifiedName(), row.arguments(), created);
                case ListPlan list -> {
                    unit(list.row(), created);
                    if (list.hasEmpty()) unit(list.empty(), created);
                }
                case ShowPlan show -> {
                    unit(show.whenTrue(), created);
                    unit(show.whenFalse(), created);
                }
                case BoundaryText ignored -> { }
                case SlotPlan ignored -> { }
                case StaticText ignored -> { }
            }
        }
    }

    private void child(String name, List<ArgumentPlan> arguments, boolean created) {
        for (var argument : arguments) {
            if (!(argument instanceof ViewArgument view)) continue;

            for (var content : view.contents()) {
                if (content instanceof FragmentContent fragment) unit(fragment.unit(), created);
            }
        }
        if (!created || !this.created.add(name)) return;

        var component = components.get(name);
        if (component == null) {
            throw new IllegalArgumentException("The closure has no component " + name + ", and a unit that the browser creates uses it");
        }
        unit(component, true);
    }
}
