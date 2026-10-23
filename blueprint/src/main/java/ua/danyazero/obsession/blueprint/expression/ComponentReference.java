package ua.danyazero.obsession.blueprint.expression;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import ua.danyazero.obsession.blueprint.FieldValue;
import ua.danyazero.obsession.blueprint.Position;

public record ComponentReference(
    String qualifiedName,
    List<FieldValue> props,
    List<FieldValue> seeds,
    Position position
) implements Expression {
    
    public ComponentReference {
        props = List.copyOf(props);
        seeds = List.copyOf(seeds);
    }

    @Override 
    public Set<String> reactiveRefs() {
        return Stream.concat(props.stream(), seeds.stream())
            .flatMap(it -> it.value().reactiveRefs().stream())
            .collect(Collectors.toSet());
    }
    
}