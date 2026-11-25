package ua.danyazero.obsession.blueprint.expression;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import ua.danyazero.obsession.blueprint.Argument;
import ua.danyazero.obsession.blueprint.FieldValue;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.Target;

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