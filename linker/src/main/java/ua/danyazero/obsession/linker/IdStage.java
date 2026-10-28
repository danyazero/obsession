package ua.danyazero.obsession.linker;

import ua.danyazero.obsession.blueprint.ComponentUnit;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.Unit;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.diagnostics.Frame;
import ua.danyazero.obsession.blueprint.diagnostics.Problem;
import ua.danyazero.obsession.blueprint.diagnostics.Severity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.Function;

public class IdStage {

    private IdStage() { }

    static Ids of(Closure closure) {
        return of(closure, ComponentId::of);
    }

    static Ids of(Closure closure, Function<String, String> idOf) {
        var byName = new LinkedHashMap<String, String>();
        var owners = new HashMap<String, Unit>();
        var problems = new ArrayList<Problem>();

        for (var unit : closure.units().values()) {
            var id = idOf.apply(unit.qualifiedName());
            byName.put(unit.qualifiedName(), id);

            var first = owners.putIfAbsent(id, unit);
            if (first != null) problems.add(collision(first, unit, id));
        }

        return new Ids(byName, problems);
    }

    private static Problem collision(Unit first, Unit second, String id) {
        return new Problem(ErrorCode.LINK_ID_COLLISION,
                List.of(first.qualifiedName(), second.qualifiedName(), id),
                Severity.ERROR,
                List.of(frameOf(first), frameOf(second))
        );
    }

    private static Frame frameOf(Unit unit) {
        return switch (unit) {
            case ComponentUnit component ->
                    new Frame(unit.qualifiedName(), component.blueprint().sourceFile(), Position.NONE);
        };
    }
}
