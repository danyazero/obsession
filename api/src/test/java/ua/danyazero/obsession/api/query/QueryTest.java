package ua.danyazero.obsession.api.query;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import javax.tools.*;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class QueryTest {

    private static final String HEADER = """
            import ua.danyazero.obsession.api.action.ErrorDetails;
            import ua.danyazero.obsession.api.list.ReactiveList;
            import ua.danyazero.obsession.api.query.Query;
            import java.io.IOException;
            import java.util.List;
            import static ua.danyazero.obsession.api.action.HandlerStatus.*;

            class T {
                interface Products { List<String> find(String text) throws IOException; }
                interface Prices { int of(String name); }
                interface Clock { long now(); }
                static class Invalid extends RuntimeException implements ErrorDetails<List<String>> {
                    public List<String> details() { return List.of(); }
                }
                String text = "";
                String filter;
                final long id;
                T(String filter, long id) { this.filter = filter; this.id = id; }
                final Query<ReactiveList<String>> found =
                        Query.of((Products products) -> ReactiveList.copyOf(products.find(text)))
                             .debounce("300ms")
                             .enabled(() -> filter.length() >= 2);
                void save(Products products) { }
            """;

    @Test
    void query_takesALambdaWithUpToThreeDependencies() {
        assertEquals(List.of(), errorsOf("""
                final Query<Integer> price = Query.of((Products products, Prices prices) ->
                        prices.of(products.find(filter).getFirst()));
                final Query<Long> age = Query.of((Products products, Prices prices, Clock clock) ->
                        clock.now() - prices.of(text));"""));
    }

    @Test
    void query_readsTheDataOfAnotherQuery() {
        assertEquals(List.of(), errorsOf(
                "final Query<Integer> price = Query.of((Prices prices) -> prices.of(found.data().toList().getFirst()));"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "final Query<Integer> size = Query.of(() -> 1);",
            "final Query<String> first = Query.of((Products products) -> products.find(text));",
            "final Query<List<String>> all = Query.of((Products products) -> products.find(text)).enabled(true);"
    })
    void wrongQuery_isRejectedByJavac(String query) {
        assertFalse(errorsOf(query).isEmpty());
    }

    @Test
    void queryOfAFinalProp_isRejectedByJavac() {
        assertEquals(List.of("variable id might not have been initialized"),
                errorsOf("final Query<Integer> price = Query.of((Prices prices) -> prices.of(\"\" + id));"));
    }

    @Test
    void statusFunctions_takeAQueryAndAHandler() {
        assertEquals(List.of(), errorsOf("""
                void use() {
                    boolean query = isPending(found) || isFailed(found) || failedWith(found, Invalid.class);
                    boolean handler = isPending(this::save) || isFailed(this::save);
                    String error = errorOf(found) + errorOf(this::save);
                    List<String> problems = detailsOf(found, Invalid.class);
                    clearError(found);
                }"""));
    }

    @Test
    void detailsOf_rejectsAnExceptionWithoutDetails() {
        assertFalse(errorsOf("void use() { Object problems = detailsOf(found, IOException.class); }").isEmpty());
    }

    @Test
    void declaration_callsNeitherTheServiceNorTheCondition() {
        var query = assertDoesNotThrow(() -> Query.of((String text) -> fail("The service is called"))
                .debounce("300ms")
                .enabled(() -> fail("The condition is called")));

        assertNotNull(query);
    }

    @Test
    void data_beforeTheRun_isAnErrorWithTheReason() {
        var query = Query.of((String text) -> text.length());

        var error = assertThrows(IllegalStateException.class, query::data);
        assertEquals("The query has no data yet. A query runs after the constructor and the loaders of its component, "
                + "so they cannot read it", error.getMessage());
    }

    @Test
    void data_isTheValueOfTheRun_andNullAfterAFailureOrWhenTheQueryIsSkipped() {
        var query = new ServerQuery<Integer>();

        query.finish(new QueryResult.Value<>(3));
        assertEquals(3, query.data());
        query.finish(new QueryResult.Failure<>(UUID.randomUUID(), new IllegalStateException()));
        assertNull(query.data());
        query.finish(new QueryResult.Skipped<>());
        assertNull(query.data());
    }

    @Test
    void refetch_isOnlyForTheBrowser() {
        assertThrows(UnsupportedOperationException.class, Query.of((String text) -> text.length())::refetch);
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
