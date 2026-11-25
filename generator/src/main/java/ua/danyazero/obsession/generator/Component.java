package ua.danyazero.obsession.generator;

import ua.danyazero.obsession.blueprint.ComponentBlueprint;
import ua.danyazero.obsession.plan.UnitPlan;

public record Component(
        String hash,
        ComponentBlueprint blueprint,
        UnitPlan plan
) { }