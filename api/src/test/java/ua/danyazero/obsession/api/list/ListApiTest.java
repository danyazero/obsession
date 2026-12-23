package ua.danyazero.obsession.api.list;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import javax.tools.*;
import java.net.URI;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

public class ListApiTest {

    private static final String HEADER = """
            import ua.danyazero.obsession.api.list.*;
            import ua.danyazero.obsession.api.view.*;
            import ua.danyazero.obsession.api.component.*;

            class T {
                enum Status { OPEN, DONE }
                record TaskData(int id, String data, Status status) { }
                record Task(Ref<TaskData> task) implements StaticComponent {
                    public StaticView render() { return null; }
                }
                ReactiveChild header;
                ReactiveList<TaskData> tasks;
                Ref<TaskData> task;
            """;

    @Test
    void list_filtersSortsAndCounts() {
        assertEquals(List.of(), errorsOf("""
                void use() {
                    ReactiveList<TaskData> visible = tasks.where(t -> t.status() == Status.OPEN).sortedBy(TaskData::data).reversed();
                    int n = visible.size() + visible.count(t -> t.id() > 3);
                    int total = tasks.sumOfInt(TaskData::id) + tasks.sumOfInt(t -> t.id() * 2);
                    double average = tasks.sumOfDouble(t -> t.id()) / tasks.size();
                }"""));
    }

    @Test
    void each_takesAFactoryOfRefs_withAnOptionalKeyAndAnEmptyView() {
        assertEquals(List.of(), errorsOf("""
                void use() {
                    ReactiveEach<TaskData> a = tasks.each(TaskData::id, task -> new Task(task));
                    ReactiveEach<TaskData> b = tasks.each(TaskData::id, Task::new).empty(header);
                    ReactiveEach<TaskData> c = tasks.where(t -> true).each(TaskData::id, task -> new Task(task)).empty(header);
                    ReactiveEach<TaskData> d = tasks.each(Task::new).empty(header);
                }"""));
    }

    @Test
    void ref_hasTheReadsAndTheActionsOfTheSpecification() {
        assertEquals(List.of(), errorsOf("""
                void use() {
                    TaskData value = task.get();
                    task.set(TaskData::data, "x");
                    task.edit().with(TaskData::data, "x").with(TaskData::status, Status.DONE).save();
                    TaskData changed = task.edit().with(TaskData::status, Status.DONE).value();
                    task.update(changed);
                    task.remove();
                    int place = task.index();
                    boolean edge = task.isFirst() || task.isLast();
                }"""));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "TaskData first = tasks.get(0);",
            "tasks.remove(0);",
            "tasks.set(0, null);",
            "tasks.addAll(java.util.List.of());",
            "long n = tasks.stream().count();",
            "java.util.List<TaskData> all = tasks;",
    })
    void methodOfAJavaList_isRejectedByJavac(String statement) {
        assertFalse(errorsOf("void use() { " + statement + " }").isEmpty());
    }

    @Test
    void list_givesACopyForAService_andCanBeIterated() {
        assertEquals(List.of(), errorsOf("""
                void use() {
                    java.util.List<TaskData> all = tasks.toList();
                    for (TaskData task : tasks) { }
                }"""));
    }

    @Test
    void sortingByAValueThatIsNotComparable_isRejectedByJavac() {
        assertFalse(errorsOf("void use() { tasks.sortedBy(t -> new Object()); }").isEmpty());
    }

    @Test
    void setWithAValueOfAnotherType_isNotCaughtByJavac() {
        assertEquals(List.of(), errorsOf("void use() { task.set(TaskData::status, \"DONE\"); }"));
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
