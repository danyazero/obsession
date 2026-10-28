package ua.danyazero.obsession.linker;

import ua.danyazero.obsession.blueprint.ComponentUnit;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.Unit;
import ua.danyazero.obsession.blueprint.diagnostics.Frame;
import ua.danyazero.obsession.blueprint.expression.Expression;

public class Units {

    private Units() { }

    public static Expression viewOf(Unit unit) {
        return switch (unit) {
            case ComponentUnit component -> component.blueprint().view();
        };
    }

    public static String sourceFileOf(Unit unit) {
        return switch (unit) {
            case ComponentUnit component -> component.blueprint().sourceFile();
        };
    }

    public static boolean isInlinable(Unit unit) {
        return switch (unit) {
            case ComponentUnit component -> component.blueprint().state().isEmpty();
        };
    }

    public static Frame frameOf(Unit unit, Position position) {
        return new Frame(unit.qualifiedName(), sourceFileOf(unit), position);
    }
}
