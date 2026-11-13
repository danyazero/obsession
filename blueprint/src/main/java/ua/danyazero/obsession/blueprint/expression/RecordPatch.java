package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.FieldValue;
import ua.danyazero.obsession.blueprint.Position;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public record RecordPatch(
        Expression base,
        List<FieldValue> changes,
        Position position
) implements Expression {

    public RecordPatch {
        changes = List.copyOf(changes);
        if (changes.isEmpty()) {
            throw new IllegalArgumentException("A patch fo a record changes at least one field");
        }
    }

    @Override
    public Set<String> reactiveRefs() {
        return Stream.concat(Stream.of(base), changes.stream().map(FieldValue::value))
                .flatMap(it -> it.reactiveRefs().stream())
                .collect(Collectors.toUnmodifiableSet());
    }
}
