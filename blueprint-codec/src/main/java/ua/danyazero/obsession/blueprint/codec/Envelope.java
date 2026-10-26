package ua.danyazero.obsession.blueprint.codec;

import ua.danyazero.obsession.blueprint.Unit;

public record Envelope(
    int format,
    String version,
    Unit unit
) { }