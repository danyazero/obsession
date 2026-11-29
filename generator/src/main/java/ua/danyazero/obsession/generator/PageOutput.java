package ua.danyazero.obsession.generator;

import ua.danyazero.obsession.generator.names.ClassName;

public record PageOutput(
        ClassName shell,
        String source,
        Source bundle,
        Source stylesheet
) {

    public boolean hasStylesheet() {
        return stylesheet != null;
    }
}
