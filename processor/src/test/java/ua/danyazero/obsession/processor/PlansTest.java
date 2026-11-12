package ua.danyazero.obsession.processor;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.plan.ElementPlan;
import ua.danyazero.obsession.plan.ListPlan;
import ua.danyazero.obsession.plan.RowComponent;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class PlansTest {
    private static final String HEADER = """
            import static ua.danyazero.obsession.api.elements.ReactiveElements.div;
            import ua.danyazero.obsession.api.State;
            import ua.danyazero.obsession.api.Text;
            import ua.danyazero.obsession.api.component.*;
            import ua.danyazero.obsession.api.view.*;
            """;

    private final ObsessionProcessor processor = new ObsessionProcessor();

    @Test
    void conditionInTheView_isReportedAsAnError_andDoesNotCrashTheCompiler() {
        var result = Compilation.run(processor, HEADER + """
                @ua.danyazero.obsession.api.Page
                class Home implements ReactiveComponent {
                    @State int count;
                    public ReactiveView render() {
                        return div(count > 0 ? div(Text.of("yes")) : div(Text.of("no")));
                    }
                }
                """);

        assertEquals(1, result.errors().size(), result.errors().toString());
        assertTrue(result.errors().getFirst().contains("ConditionExpression"), result.errors().toString());
        assertTrue(processor.getLinks().get("Home").plans().isEmpty());
    }

    @Test
    void listInTheView_isPlannedWithARowThatIsAComponent() {
        var result = Compilation.run(processor, HEADER + """
                import ua.danyazero.obsession.api.list.*;
                enum Status { OPEN, DONE }
                record TaskData(int id, String data, Status status) { }
                class Task implements ReactiveComponent {
                    @State int clicks;
                    Ref<TaskData> task;
                    Task(Ref<TaskData> task) { this.task = task; }
                    public ReactiveView render() { return div(); }
                }
                @ua.danyazero.obsession.api.Page
                class Home implements ReactiveComponent {
                    @State ReactiveList<TaskData> tasks;
                    public ReactiveView render() {
                        return div(tasks.each(TaskData::id, task -> new Task(task)));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());

        var plan = processor.getLinks().get("Home").planOf("Home");
        var root = assertInstanceOf(ElementPlan.class, plan.roots().getFirst());
        var list = assertInstanceOf(ListPlan.class, root.children().getFirst());

        assertEquals("id", list.keyField());
        assertEquals("task", list.itemName());
        assertEquals("Task", assertInstanceOf(RowComponent.class, list.row().roots().getFirst()).qualifiedName());
    }

    @Test
    void rowThatIsAComponentWithoutState_isPlacedIntoTheRow() {
        var result = Compilation.run(processor, HEADER + """
                import ua.danyazero.obsession.api.list.*;
                enum Status { OPEN, DONE }
                record TaskData(int id, String data, Status status) { }
                class Task implements ReactiveComponent {
                    Ref<TaskData> task;
                    Task(Ref<TaskData> task) { this.task = task; }
                    public ReactiveView render() { return div(); }
                }
                @ua.danyazero.obsession.api.Page
                class Home implements ReactiveComponent {
                    @State ReactiveList<TaskData> tasks;
                    public ReactiveView render() {
                        return div(tasks.each(TaskData::id, task -> new Task(task)));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());

        var plan = processor.getLinks().get("Home").planOf("Home");
        var list = assertInstanceOf(ListPlan.class,
                assertInstanceOf(ElementPlan.class, plan.roots().getFirst()).children().getFirst());

        assertEquals("div", assertInstanceOf(ElementPlan.class, list.row().roots().getFirst()).tag());
    }
}
