package ua.danyazero.obsession.blueprint;

import java.util.List;

public record ConstructorBinding(

    List<String> parameterTypes,
    List<ParameterBinding> parameters
) {

    public ConstructorBinding {
        parameterTypes = List.copyOf(parameterTypes);
        parameters = List.copyOf(parameters);

        if (parameterTypes.size() != parameters.size()) {
            throw new IllegalArgumentException("A constructor binding must bind every parameter: " + parameterTypes + " against " + parameters);
        }
    }

    public String signature() {
        return String.join(",", parameterTypes);
    }
}