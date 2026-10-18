package ua.danyazero;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;

class Problems {

    private final List<Problem> problems = new ArrayList<>();

    void error(String source, String message) {
        problems.add(new Problem(Severity.ERROR, source, message));
    }

    void warning(String source, String message) {
        problems.add(new Problem(Severity.WARNING, source, message));
    }

    void printTo(PrintStream stream) {
        problems.forEach(it -> stream.println(it.source() + " " + it.severity() + ": " + it.message()));
    }

    boolean hasErrors() {
        return problems.stream().anyMatch(it -> it.severity() == Severity.ERROR);
    }
}