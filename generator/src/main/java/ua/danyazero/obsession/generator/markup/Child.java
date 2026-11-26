package ua.danyazero.obsession.generator.markup;

import ua.danyazero.obsession.plan.ComponentPlan;

public record Child(
        ComponentPlan component
) implements Op { }
