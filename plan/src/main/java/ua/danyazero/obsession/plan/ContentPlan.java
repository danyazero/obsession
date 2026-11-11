package ua.danyazero.obsession.plan;

public sealed interface ContentPlan permits FragmentContent, TextContent {
    String slot();

    BoundaryId id();
}
