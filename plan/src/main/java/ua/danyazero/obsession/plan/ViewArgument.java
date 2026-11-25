package ua.danyazero.obsession.plan;

import java.util.List;

public record ViewArgument(
        String type,
        List<ContentPlan> contents
) implements ArgumentPlan {

    public ViewArgument {
        contents = List.copyOf(contents);
    }
}
