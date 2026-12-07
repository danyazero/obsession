package ua.danyazero.obsession.plan;

import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.VariableExpression;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class Locals {

    private final Map<String, Expression> initializers = new HashMap<>();

    private Locals() { }

    public static Locals of(UnitPlan component) {
        var locals = new Locals();
        locals.unit(component);

        return locals;
    }

    public Set<String> dependenciesOf(Expression value) {
        var dependencies = new HashSet<String>();
        for (var ref : value.reactiveRefs()) {
            if (ref.startsWith(VariableExpression.LOCAL_REF)) {
                dependencies.addAll(dependenciesOf(initializerOf(ref.substring(VariableExpression.LOCAL_REF.length()))));
            } else {
                dependencies.add(ref);
            }
        }

        return Set.copyOf(dependencies);
    }

    private Expression initializerOf(String name) {
        var initializer = initializers.get(name);
        if (initializer == null) {
            throw new IllegalStateException("The plan has no local variable '" + name + "', but a value reads it");
        }

        return initializer;
    }

    private void unit(UnitPlan unit) {
        for (var local : unit.locals()) {
            if (initializers.putIfAbsent(local.name(), local.value()) != null) {
                throw new IllegalStateException("The plan of " + unit.owner() + " declares the local variable '" + local.name() + "' two times");
            }
        }
        nodes(unit.roots());
    }

    private void nodes(List<PlanNode> nodes) {
        for (var node : nodes) {
            switch (node) {
                case ElementPlan element -> nodes(element.children());
                case ComponentPlan child -> arguments(child.arguments());
                case RowComponent row -> arguments(row.arguments());
                case ListPlan list -> unit(list.row());
                case ShowPlan show -> {
                    unit(show.whenTrue());
                    unit(show.whenFalse());
                }
                case BoundaryText ignored -> { }
                case SlotPlan ignored -> { }
                case StaticText ignored -> { }
            }
        }
    }

    private void arguments(List<ArgumentPlan> arguments) {
        for (var argument : arguments) {
            if (!(argument instanceof ViewArgument view)) continue;

            for (var content : view.contents()) {
                if (content instanceof FragmentContent fragment) unit(fragment.unit());
            }
        }
    }
}
