package ua.danyazero.obsession.generator.markup;

public record Push(
        String closing
) implements Op {

    public Push {
        if (closing.isEmpty()) {
            throw new IllegalArgumentException("A Push operation has text");
        }
    }
}
