package ua.danyazero.obsession.plan;

public sealed interface PlanNode permits ComponentPlan, ContentPlan, ElementPlan, SlotPlan, TextPlan {
    int NONE = -1;
}
