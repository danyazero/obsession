package ua.danyazero.obsession.generator.js;

import ua.danyazero.obsession.plan.*;

import java.util.List;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.stream.Collectors;

public record UnitParts(
        List<BoundElement> elements,
        List<BoundaryText> texts,
        String children
) {

    public UnitParts {
        elements = List.copyOf(elements);
    }

    public static UnitParts of(UnitPlan unit) {
        var elements = new TreeMap<Integer, BoundElement>();
        var children = new TreeMap<Integer, Character>();
        var texts = new TreeMap<Integer, BoundaryText>();
        nodes(unit.roots(), elements, children, texts);

        return new UnitParts(
                numbered(elements, "bound elements"),
                List.copyOf(texts.values()),
                numbered(children, "child boundaries").stream()
                        .map(String::valueOf)
                        .collect(Collectors.joining())
        );
    }

    private static void nodes(
            List<PlanNode> nodes,
            SortedMap<Integer, BoundElement> elements,
            SortedMap<Integer, Character> children,
            SortedMap<Integer, BoundaryText> texts
    ) {
        for (var node : nodes) {
            switch (node) {
                case BoundElement element -> {
                    put(elements, element.address().value(), element);
                    nodes(element.children(), elements, children, texts);
                }
                case PlainElement element -> nodes(element.children(), elements, children, texts);
                case BoundaryText text -> {
                    put(children, text.id().value(), 't');
                    texts.put(text.id().value(), text);
                }
                case ComponentPlan child -> {
                    put(children, child.id().value(), 'c');
                    arguments(child.arguments(), children);
                }
                case RowComponent row -> arguments(row.arguments(), children);
                case ListPlan list -> put(children, list.id().value(), 'l');
                case ShowPlan show -> put(children, show.id().value(), 's');
                case SlotPlan ignored -> { }
                case StaticText ignored -> { }
            }
        }
    }

    private static void arguments(List<ArgumentPlan> arguments, SortedMap<Integer, Character> children) {
        for (var argument : arguments) {
            if (!(argument instanceof ViewArgument view)) continue;

            for (var content : view.contents()) {
                put(children, content.id().value(), 'o');
            }
        }
    }

    private static void put(SortedMap<Integer, BoundElement> elements, int number, BoundElement value) {
        if (elements.putIfAbsent(number, value) != null) {
            throw new IllegalArgumentException("More than one bound element in a unit has the number " + number);
        }
    }

    private static void put(SortedMap<Integer, Character> children, int number, Character value) {
        if (children.putIfAbsent(number, value) != null) {
            throw new IllegalArgumentException("More than one child boundary in a unit has the number " + number);
        }
    }

    private static<T> List<T> numbered(SortedMap<Integer, T> elements, String what) {
        var expected = 0;
        for (var number : elements.keySet()) {
            if (number != expected++) {
                throw new IllegalArgumentException("The " + what + " of a unit should have the numbers 0 to n-1, but they have " + elements.keySet());
            }
        }

        return List.copyOf(elements.values());
    }

}
