package ua.danyazero.obsession.generator;

import ua.danyazero.obsession.blueprint.ComponentBlueprint;
import ua.danyazero.obsession.plan.UnitPlan;

public record ComponentInput(
        ComponentBlueprint blueprint,
        String hash,
        UnitPlan plan
) {
    public static ComponentInput of(Component component) {
        return new ComponentInput(component.blueprint(), component.hash(), component.plan());
    }
}
