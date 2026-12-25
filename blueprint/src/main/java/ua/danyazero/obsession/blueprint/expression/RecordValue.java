package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.FieldValue;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.type.TypeRef;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public record RecordValue(
        TypeRef type,
        List<FieldValue> fields,
        Position position
) implements Expression {

    public RecordValue {
        fields = List.copyOf(fields);
    }

    @Override
    public Set<String> reactiveRefs() {
        return fields.stream()
                .flatMap(it -> it.value().reactiveRefs().stream())
                .collect(Collectors.toUnmodifiableSet());
    }
}
