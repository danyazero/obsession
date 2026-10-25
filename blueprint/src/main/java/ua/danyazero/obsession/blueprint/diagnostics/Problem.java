package ua.danyazero.obsession.blueprint.diagnostics;

import java.util.List;

public record Problem(
    ErrorCode code,
    List<String> args,
    Severity severity,
    List<Frame> trail
) {
    public Problem {
        args = List.copyOf(args);
        trail = List.copyOf(trail);
    }

    public String message() {
        return code.format(args().toArray());
    }
}