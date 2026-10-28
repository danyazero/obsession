package ua.danyazero.obsession.linker;

import ua.danyazero.obsession.blueprint.ComponentUnit;
import ua.danyazero.obsession.blueprint.Unit;
import ua.danyazero.obsession.blueprint.diagnostics.Frame;
import ua.danyazero.obsession.blueprint.expression.ComponentReference;

public record Referrer(Unit unit, ComponentReference reference) {
    Frame frame() {
        return new Frame(unit.qualifiedName(), sourceFileOf(unit), reference.position());
    }

    private String sourceFileOf(Unit unit) {
        return switch (unit) {
            case ComponentUnit component -> component.blueprint().sourceFile();
        };
    }
}
