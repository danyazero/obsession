package ua.danyazero.obsession.plan;

public sealed interface ArgumentPlan permits ValueArgument, ViewArgument {
    String type();
}
