package ua.danyazero.obsession.generator.markup;

import java.util.List;

public record Markup(
        List<Op> ops
) {

    public Markup {
        ops = List.copyOf(ops);
    }
}
