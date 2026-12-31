package ua.danyazero.obsession.blueprint.expression;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import ua.danyazero.obsession.blueprint.Argument;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.RefFacet;
import ua.danyazero.obsession.blueprint.VariableKind;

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
                .flatMap(it -> reactiveRefs(it.value()))
                .collect(Collectors.toSet());
    }

    private static Stream<String> reactiveRefs(Expression argument) {
        return argument instanceof VariableExpression item && item.kind() == VariableKind.LOOP_ITEM
                ? Stream.of(RefFacet.values()).map(it -> item.ref() + "#" + it.dependency())
                : argument.reactiveRefs().stream();
    }
    
}