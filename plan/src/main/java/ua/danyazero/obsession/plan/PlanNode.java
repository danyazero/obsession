package ua.danyazero.obsession.plan;

public sealed interface PlanNode permits BoundaryText, ComponentPlan, ElementPlan, SlotPlan, StaticText { }
