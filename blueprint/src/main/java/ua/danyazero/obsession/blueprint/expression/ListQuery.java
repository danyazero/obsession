package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.ListStage;
import ua.danyazero.obsession.blueprint.Position;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public record ListQuery(
        Expression root,
        List<ListStage> stages,
        Position position
) implements Expression {

    public ListQuery {
        if (root instanceof ListQuery inner) {
            stages = Stream.concat(inner.stages().stream(), stages.stream()).toList();
            root = inner.root();
        }

        stages = List.copyOf(stages);
        if (stages.isEmpty()) {
            throw new IllegalArgumentException("A query of a list has at least one stage");
        }
    }

    @Override
    public Set<String> reactiveRefs() {
        var predicates = new ArrayList<Expression>();
        for (var stage : stages) {
            if (stage instanceof ListStage.Where where) {
                predicates.add(where.predicate());
            }
        }

        return Stream.concat(Stream.of(root), predicates.stream())
                .flatMap(it -> it.reactiveRefs().stream())
                .collect(Collectors.toUnmodifiableSet());
    }
}
