package ua.danyazero.obsession.generator;

import ua.danyazero.obsession.generator.names.ClassName;

public record ComponentOutput(
        ClassName name,
        String source
) { }
