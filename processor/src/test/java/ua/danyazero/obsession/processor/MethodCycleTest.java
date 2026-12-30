package ua.danyazero.obsession.processor;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.FieldSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

public class MethodCycleTest {

    private static final String HOME = """
            package app;
            import static ua.danyazero.obsession.api.action.HandlerStatus.isPending;
            import static ua.danyazero.obsession.api.elements.ReactiveElements.*;
            import ua.danyazero.obsession.api.*;
            import ua.danyazero.obsession.api.component.*;
            import ua.danyazero.obsession.api.view.*;
            interface Notes { void save(int count); }
            record Name(String text) implements ReactiveComponent {
                public ReactiveView render() { return button(it -> it.onClick(this::read), Text.of(text)); }
                void read() { var now = text(); }
            }
            @Page(path = "/")
            class Home implements ReactiveComponent {
                @State int count;
                @Load void load() { count = depth(3); }
                public ReactiveView render() {
                    return div(new Name("a"), button(it -> it.onClick(this::start), Text.of("Count: " + count)));
                }
                int depth(int n) { return n == 0 ? 0 : depth(n - 1); }
                static int half(int n) { return n < 2 ? 0 : 1 + half(n / 2); }
                %s
            }
            """;

    static final List<Arguments> PERMITTED = List.of(
            argumentSet("status of the method itself", "void start(Notes notes) { if (isPending(this::start)) return; notes.save(count); }"),
            argumentSet("one method two times", "void start() { step(); step(); } void step() { count++; }"),
            argumentSet("recursion in code of the server", "void start(Notes notes) { notes.save(half(count)); }")
    );

    @ParameterizedTest
    @FieldSource("PERMITTED")
    void methodThatDoesNotReachItself_isPermitted(String methods) {
        assertEquals(List.of(), Compilation.run(new ObsessionProcessor(), HOME.formatted(methods)).errors());
    }

    static final List<Arguments> CYCLES = List.of(
            argumentSet("method that calls itself", "void start() { count++; start(); }", "start"),
            argumentSet("through this", "void start() { if (count < 3) { count++; this.start(); } }", "start"),
            argumentSet("through a second method", "void start() { step(); } void step() { start(); }", "start"),
            argumentSet("cycle after the first method", "void start() { step(); } void step() { next(); } void next() { step(); }", "step")
    );

    @ParameterizedTest
    @FieldSource("CYCLES")
    void methodThatReachesItself_isReportedOneTime(String methods, String name) {
        var errors = Compilation.run(new ObsessionProcessor(), HOME.formatted(methods)).errors();

        assertEquals(1, errors.size(), errors.toString());
        assertTrue(errors.getFirst().startsWith("OBS-STMT-HELPER-RECURSION: The method '" + name + "'"), errors.getFirst());
    }
}
