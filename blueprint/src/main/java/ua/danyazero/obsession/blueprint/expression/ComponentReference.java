package ua.danyazero.obsession.blueprint.expression;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import ua.danyazero.obsession.blueprint.Argument;
import ua.danyazero.obsession.blueprint.Position;

public record ComponentReference(
    String qualifiedName,
    List<Argument> arguments,
    Position position
) implements Expression {
    
    public ComponentReference {
        arguments = List.copyOf(arguments);
    }

    @Override 
    public Set<String> reactiveRefs() {
        return arguments.stream()
                .flatMap(it -> it.value().reactiveRefs().stream())
                .collect(Collectors.toSet());
    }
    
}