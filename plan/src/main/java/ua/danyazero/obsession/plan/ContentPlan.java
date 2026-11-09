package ua.danyazero.obsession.plan;

public record ContentPlan(
        String slot,
        int id,
        UnitPlan unit
) implements PlanNode { }
