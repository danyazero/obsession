package ua.danyazero.obsession.processor;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.plan.ElementPlan;
import ua.danyazero.obsession.plan.ListPlan;
import ua.danyazero.obsession.plan.RowComponent;
import ua.danyazero.obsession.plan.ShowPlan;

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
    void nodeThePlanDoesNotKnow_isReportedAsAnError_andDoesNotCrashTheCompiler() {
        var result = Compilation.run(processor, HEADER + """
                @ua.danyazero.obsession.api.Page
                class Home implements ReactiveComponent {
                    @State int count;
                    public ReactiveView render() {
                        return div(count > 0 ? Text.of("yes") : div(Text.of("no")));
                    }
                }
                """);

        assertEquals(1, result.errors().size(), result.errors().toString());
        assertTrue(result.errors().getFirst().contains("a branch that is TextNode"), result.errors().toString());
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

    @Test
    void conditionInTheView_isPlannedWithABranchForEachSide() {
        var result = Compilation.run(processor, HEADER + """
                @ua.danyazero.obsession.api.Page
                class Home implements ReactiveComponent {
                    @State int count;
                    public ReactiveView render() {
                        return div(count > 0 ? div(Text.of("yes")) : null, count > 5 ? div() : div(Text.of("no")));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());

        var root = assertInstanceOf(ElementPlan.class, processor.getLinks().get("Home").planOf("Home").roots().getFirst());
        var first = assertInstanceOf(ShowPlan.class, root.children().get(0));
        var second = assertInstanceOf(ShowPlan.class, root.children().get(1));

        assertEquals(1, first.whenTrue().roots().size());
        assertTrue(first.whenFalse().roots().isEmpty());
        assertEquals(1, second.id().value());
    }
}
