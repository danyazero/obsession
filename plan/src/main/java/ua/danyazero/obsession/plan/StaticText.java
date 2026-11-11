package ua.danyazero.obsession.plan;

import ua.danyazero.obsession.blueprint.expression.LiteralExpression;

public record StaticText(LiteralExpression value) implements PlanNode { }