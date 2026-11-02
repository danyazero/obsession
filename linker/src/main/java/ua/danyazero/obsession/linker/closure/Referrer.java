package ua.danyazero.obsession.linker.closure;

import ua.danyazero.obsession.blueprint.Unit;
import ua.danyazero.obsession.blueprint.diagnostics.Frame;
import ua.danyazero.obsession.blueprint.expression.ComponentReference;
import ua.danyazero.obsession.linker.Units;

public record Referrer(Unit unit, ComponentReference reference) {
    Frame frame() {
        return Units.frameOf(unit, reference.position());
    }
}
