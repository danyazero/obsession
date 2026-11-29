package ua.danyazero.obsession.generator.js;

import ua.danyazero.obsession.plan.*;

import java.util.List;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.stream.Collectors;

public record UnitParts(
        List<BoundElement> elements,
        List<PlanNode> boundaries,
        List<SlotPlan> slots,
        String children
) {

    public UnitParts {
        elements = List.copyOf(elements);
        boundaries = List.copyOf(boundaries);
    }

    public static UnitParts of(UnitPlan unit) {
        var elements = new TreeMap<Integer, BoundElement>();
        var children = new TreeMap<Integer, Character>();
        var boundaries = new TreeMap<Integer, PlanNode>();
        var slots = new TreeMap<Integer, SlotPlan>();
        nodes(unit.roots(), elements, boundaries, slots, children);

        return new UnitParts(
                numbered(elements, "bound elements"),
                List.copyOf(boundaries.values()),
                List.copyOf(slots.values()),
                numbered(children, "child boundaries").stream()
                        .map(String::valueOf)
                        .collect(Collectors.joining())
        );
    }

    public boolean isEmpty() {
        return elements.isEmpty() && boundaries.isEmpty() && slots.isEmpty();
    }

    private static void nodes(
            List<PlanNode> nodes,
            SortedMap<Integer, BoundElement> elements,
            SortedMap<Integer, PlanNode> boundaries,
            SortedMap<Integer, SlotPlan> slots,
            SortedMap<Integer, Character> children
    ) {
        for (var node : nodes) {
            switch (node) {
                case BoundaryText text -> {
                    put(children, text.id().value(), 't');
                    boundaries.put(text.id().value(), text);
                }
                case ComponentPlan child -> {
                    put(children, child.id().value(), 'c');
                    boundaries.put(child.id().value(), child);
                    arguments(child.arguments(), children);
                }
                case BoundElement element -> {
                    put(elements, element.address().value(), element);
                    nodes(element.children(), elements, boundaries, slots, children);
                }
                case PlainElement element -> nodes(element.children(), elements, boundaries, slots, children);
                case RowComponent row -> arguments(row.arguments(), children);
                case ListPlan list -> {
                    put(children, list.id().value(), 'l');
                    boundaries.put(list.id().value(), list);
                }
                case ShowPlan show -> {
                    put(children, show.id().value(), 's');
                    boundaries.put(show.id().value(), show);
                }
                case SlotPlan slot -> slots.put(slot.id(), slot);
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
