package ua.danyazero.obsession.blueprint.diagnostics;

import ua.danyazero.obsession.blueprint.Position;

public record Frame(
    String unit,
    String sourceFile,
    Position position
) { }