package ua.danyazero.obsession.linker;

import ua.danyazero.obsession.blueprint.UnitLookup;
import ua.danyazero.obsession.blueprint.diagnostics.Problem;

import java.util.ArrayList;

public final class Linker {

    private Linker() { }

    public static LinkResult link(String root, UnitLookup source) {
        var closure = ClosureStage.of(root, source);
        var ids = IdStage.of(closure);
        var inlined = InlineStage.of(root, closure);

        var problems = new ArrayList<Problem>();
        problems.addAll(closure.problems());
        problems.addAll(ids.problems());
        problems.addAll(inlined.problems());

        return new LinkResult(root, ids.byName(), inlined.views(), problems);
    }
}
