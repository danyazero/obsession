package ua.danyazero.obsession.linker.id;

import ua.danyazero.obsession.blueprint.ComponentUnit;
import ua.danyazero.obsession.blueprint.Hash;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.Unit;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.diagnostics.Frame;
import ua.danyazero.obsession.blueprint.diagnostics.Problem;
import ua.danyazero.obsession.blueprint.diagnostics.Severity;
import ua.danyazero.obsession.linker.closure.Closure;
import ua.danyazero.obsession.linker.diagnostics.Diagnostics;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.Function;

import static ua.danyazero.obsession.linker.Units.frameOf;

public class IdStage {

    private IdStage() { }

    public static Ids of(Closure closure, Diagnostics diagnostics) {
        return of(closure, Hash::id, diagnostics);
    }

    static Ids of(Closure closure, Function<String, String> idOf, Diagnostics diagnostics) {
        var byName = new LinkedHashMap<String, String>();
        var owners = new HashMap<String, Unit>();

        for (var unit : closure.units().values()) {
            var id = idOf.apply(unit.qualifiedName());
            byName.put(unit.qualifiedName(), id);

            var first = owners.putIfAbsent(id, unit);
            if (first != null) diagnostics.report(collision(first, unit, id));
        }

        return new Ids(byName);
    }

    private static Problem collision(Unit first, Unit second, String id) {
        return new Problem(ErrorCode.LINK_ID_COLLISION,
                List.of(first.qualifiedName(), second.qualifiedName(), id),
                Severity.ERROR,
                List.of(frameOf(first, Position.NONE), frameOf(second, Position.NONE))
        );
    }

}
