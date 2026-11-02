package ua.danyazero.obsession.linker;

import ua.danyazero.obsession.blueprint.UnitLookup;
import ua.danyazero.obsession.linker.closure.ClosureStage;
import ua.danyazero.obsession.linker.diagnostics.Diagnostics;
import ua.danyazero.obsession.linker.id.IdStage;
import ua.danyazero.obsession.linker.inline.InlineStage;

public final class Linker {

    private Linker() { }

    public static LinkResult link(String root, UnitLookup source) {
        var diagnostics = new Diagnostics();
        var closure = ClosureStage.of(root, source, diagnostics);
        var ids = IdStage.of(closure, diagnostics);
        var inlined = InlineStage.of(root, closure, diagnostics);

        return new LinkResult(root, ids.byName(), inlined.views(), diagnostics.problems());
    }
}
