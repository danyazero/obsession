package ua.danyazero.obsession.blueprint;

import java.util.List;

public record ParameterBinding(List<Target> targets) {

    public static final ParameterBinding SERVER_ONLY = new ParameterBinding(List.of());

    public ParameterBinding {
        targets = List.copyOf(targets);
    }

    public static ParameterBinding of(Target... targets) {
        return new ParameterBinding(List.of(targets));
    }

}
