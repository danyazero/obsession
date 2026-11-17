package ua.danyazero.obsession.generator.markup;

public record Static(
        String text
) implements Op {

    public Static {
        if (text.isEmpty()) {
            throw new IllegalArgumentException("A Static operation has text");
        }
    }
}
