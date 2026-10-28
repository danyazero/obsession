package ua.danyazero.obsession.linker.diagnostics;

import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.diagnostics.Problem;
import ua.danyazero.obsession.blueprint.diagnostics.Severity;

import java.util.ArrayList;
import java.util.List;

public class Diagnostics {

    private final Trail trail;
    private final List<Problem> problems = new ArrayList<>();

    public Diagnostics(Trail trail) {
        this.trail = trail;
    }

    public void error(ErrorCode code, List<String> args, Position at) {
        problems.add(new Problem(code, args, Severity.ERROR, trail.framesAt(at)));
    }

    public List<Problem> problems() {
        return problems;
    }
}
