package ua.danyazero.obsession.generator.markup;

import ua.danyazero.obsession.plan.ShowPlan;

public record Show(
        ShowPlan condition
) implements Op { }
