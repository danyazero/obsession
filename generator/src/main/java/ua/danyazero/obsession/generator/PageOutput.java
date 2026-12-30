package ua.danyazero.obsession.generator;

import ua.danyazero.obsession.generator.names.ClassName;

import java.util.List;

public record PageOutput(
        ClassName shell,
        String source,
        Source bundle,
        List<String> modules,
        Source stylesheet
) {

    public boolean hasStylesheet() {
        return stylesheet != null;
    }
}
