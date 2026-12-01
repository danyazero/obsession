package ua.danyazero.obsession.generator.markup;

import ua.danyazero.obsession.plan.ListPlan;

public record Each(
        ListPlan list
) implements Op { }
