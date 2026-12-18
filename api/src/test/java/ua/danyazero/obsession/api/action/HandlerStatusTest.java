package ua.danyazero.obsession.api.action;

import org.junit.jupiter.api.Test;

import javax.tools.*;
import java.net.URI;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class HandlerStatusTest {

    private static final String HEADER = """
            import ua.danyazero.obsession.api.Event;
            import ua.danyazero.obsession.api.action.ErrorDetails;
            import ua.danyazero.obsession.api.dom.HTMLInputElement;
            import java.util.List;
            import static ua.danyazero.obsession.api.action.HandlerStatus.*;

            class T {
                interface Repo { void save(String text); }
                interface Mailer { void send(String text); }
                interface Clock { long now(); }
                static class Invalid extends RuntimeException implements ErrorDetails<List<String>> {
                    public List<String> details() { return List.of(); }
                }
                static class Plain extends RuntimeException { }
                record Problems() implements ErrorDetails<List<String>> {
                    public List<String> details() { return List.of(); }
                }
                String draft;
                void reset() { draft = ""; }
                void save(Repo repo) { repo.save(draft); }
                void send(Repo repo, Mailer mailer) { repo.save(draft); mailer.send(draft); }
                void stamp(Repo repo, Mailer mailer, Clock clock) { repo.save(draft + clock.now()); }
                void type(Event<HTMLInputElement> event, Repo repo) { repo.save(event.key); }
            """;

    @Test
    void everyFunction_takesAHandlerWithUpToThreeParameters() {
        assertEquals(List.of(), errorsOf("""
                void use() {
                    boolean pending = isPending(this::reset) || isPending(this::save)
                            || isPending(this::send) || isPending(this::stamp) || isPending(this::type);
                    String error = errorOf(this::save) + errorOf(this::send) + errorOf(this::stamp);
                    boolean failed = isFailed(this::save) && failedWith(this::send, IllegalStateException.class);
                    List<String> problems = detailsOf(this::stamp, Invalid.class);
                    clearError(this::type);
                }"""));
    }

    @Test
    void clearError_isCalledInACatchClause() {
        assertEquals(List.of(), errorsOf("""
                void add(Repo repo) {
                    try {
                        repo.save(draft);
                    } catch (Invalid e) {
                        clearError(this::add);
                    }
                }"""));
    }

    @Test
    void detailsOf_givesTheTypeOfTheDetails() {
        assertFalse(errorsOf("void use() { String problems = detailsOf(this::save, Invalid.class); }").isEmpty());
    }

    @Test
    void detailsOf_rejectsAnExceptionWithoutDetails() {
        assertFalse(errorsOf("void use() { Object problems = detailsOf(this::save, Plain.class); }").isEmpty());
    }

    @Test
    void detailsOf_rejectsDetailsThatAreNotAnException() {
        assertFalse(errorsOf("void use() { List<String> problems = detailsOf(this::save, Problems.class); }").isEmpty());
    }

    @Test
    void failedWith_rejectsAClassThatIsNotAnException() {
        assertFalse(errorsOf("void use() { boolean failed = failedWith(this::save, String.class); }").isEmpty());
    }

    private static List<String> errorsOf(String body) {
        var source = HEADER + body + "\n}\n";
        var file = new SimpleJavaFileObject(URI.create("string:///T.java"), JavaFileObject.Kind.SOURCE) {
            @Override public CharSequence getCharContent(boolean ignore) { return source; }
        };
        var diagnostics = new DiagnosticCollector<JavaFileObject>();
        var compiler = ToolProvider.getSystemJavaCompiler();
        var options = List.of("-proc:none", "-d", System.getProperty("java.io.tmpdir"),
                "-classpath", System.getProperty("java.class.path"));

        compiler.getTask(null, null, diagnostics, options, null, List.of(file)).call();

        return diagnostics.getDiagnostics().stream()
                .filter(it -> it.getKind() == Diagnostic.Kind.ERROR)
                .map(it -> it.getMessage(null))
                .collect(Collectors.toList());
    }
}
