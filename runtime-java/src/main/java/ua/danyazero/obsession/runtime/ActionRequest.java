package ua.danyazero.obsession.runtime;

import java.util.List;

public record ActionRequest(List<Run> runs) {

    public ActionRequest {
        if (runs == null || runs.isEmpty()) {
            throw new InvalidRequestException("The request has no runs");
        }
        runs = List.copyOf(runs);
    }

    public record Run(String action, Arguments args) {

        public Run {
            if (action == null || action.isEmpty()) {
                throw new InvalidRequestException("A run of the request has no action");
            }
            if (args == null) {
                throw new InvalidRequestException("The run " + action + " has no arguments");
            }
        }
    }
}
