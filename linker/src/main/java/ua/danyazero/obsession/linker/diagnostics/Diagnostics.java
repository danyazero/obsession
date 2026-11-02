package ua.danyazero.obsession.linker.diagnostics;

import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.diagnostics.Frame;
import ua.danyazero.obsession.blueprint.diagnostics.Problem;
import ua.danyazero.obsession.blueprint.diagnostics.Severity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class Diagnostics {

    private final List<Problem> problems = new ArrayList<>();

    public void error(ErrorCode code, List<String> args, List<Frame> trail) {
        report(new Problem(code, args, Severity.ERROR, trail));
    }

    public void report(Problem problem) {
        problems.add(problem);
    }

    public List<Problem> problems() {
        return Collections.unmodifiableList(problems);
    }

    public boolean hasErrors() {
        return problems.stream().anyMatch(it -> it.severity() == Severity.ERROR);
    }
}
