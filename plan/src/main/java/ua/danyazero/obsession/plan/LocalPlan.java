package ua.danyazero.obsession.plan;

import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.type.TypeRef;

public record LocalPlan(String name, TypeRef type, Expression value) { }
