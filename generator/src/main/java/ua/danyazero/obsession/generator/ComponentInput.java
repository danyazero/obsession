package ua.danyazero.obsession.generator;

import ua.danyazero.obsession.blueprint.ComponentBlueprint;
import ua.danyazero.obsession.plan.UnitPlan;

public record ComponentInput(
        ComponentBlueprint blueprint,
        String hash,
        UnitPlan plan
) { }
