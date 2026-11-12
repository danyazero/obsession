package ua.danyazero.obsession.plan;

public sealed interface PlanNode permits BoundaryText, ComponentPlan, ElementPlan, ListPlan, RowComponent, ShowPlan, SlotPlan, StaticText { }
