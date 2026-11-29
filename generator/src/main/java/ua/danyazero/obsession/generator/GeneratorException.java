package ua.danyazero.obsession.generator;

import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.diagnostics.Problem;
import ua.danyazero.obsession.blueprint.diagnostics.Severity;

import java.util.List;

public class GeneratorException extends RuntimeException {

    private final Problem problem;

    public GeneratorException(ErrorCode code, String... args) {
        this(new Problem(code, List.of(args), Severity.ERROR, List.of()));
    }

    private GeneratorException(Problem problem) {
        super(problem.message());
        this.problem = problem;
    }

    public Problem problem() {
        return problem;
    }
}
