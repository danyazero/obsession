package ua.danyazero.obsession.plan;

import ua.danyazero.obsession.blueprint.type.TypeRef;

import java.util.List;

public record ViewArgument(
        TypeRef type,
        List<ContentPlan> contents
) implements ArgumentPlan {

    public ViewArgument {
        contents = List.copyOf(contents);
    }
}
