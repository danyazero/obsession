package ua.danyazero.obsession.processor;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.ListKey;
import ua.danyazero.obsession.blueprint.ListStage;
import ua.danyazero.obsession.blueprint.RefActionKind;
import ua.danyazero.obsession.blueprint.VariableKind;
import ua.danyazero.obsession.blueprint.expression.BinaryExpression;
import ua.danyazero.obsession.blueprint.expression.HandlerExpression;
import ua.danyazero.obsession.blueprint.expression.ListQuery;
import ua.danyazero.obsession.blueprint.expression.ListSize;
import ua.danyazero.obsession.blueprint.expression.RefAction;
import ua.danyazero.obsession.blueprint.expression.NonNull;
import ua.danyazero.obsession.blueprint.expression.VariableExpression;
import ua.danyazero.obsession.blueprint.type.TypeRef;
import ua.danyazero.obsession.plan.*;

import java.util.List;
import java.util.Set;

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
                @ua.danyazero.obsession.api.Page(path = "/")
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
                    public ReactiveView render() { var seen = clicks; return div(); }
                }
                @ua.danyazero.obsession.api.Page(path = "/")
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

        assertEquals(new ListKey.Field("id"), list.key());
        assertEquals("task", list.itemName());
        assertEquals(TypeRef.declared("", "TaskData"), list.itemType());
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
                @ua.danyazero.obsession.api.Page(path = "/")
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
                @ua.danyazero.obsession.api.Page(path = "/")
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

    @Test
    void rowThatReadsItsRef_isBoundToTheValueOfTheItem() {
        var result = Compilation.run(processor, HEADER + """
                import ua.danyazero.obsession.api.list.*;
                record TaskData(int id, String data) { }
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State ReactiveList<TaskData> tasks;
                    public ReactiveView render() {
                        return div(tasks.each(TaskData::id, task -> div(Text.of(task.get().data()))));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());

        var plan = processor.getLinks().get("Home").planOf("Home");
        var list = assertInstanceOf(ListPlan.class,
                assertInstanceOf(ElementPlan.class, plan.roots().getFirst()).children().getFirst());
        var row = assertInstanceOf(BoundElement.class, list.row().roots().getFirst());
        assertTrue(row.text().isReactive());
        assertEquals(Set.of("item:task#value"), row.text().reactiveRefs());
    }

    @Test
    void refShownAsText_isReportedAsAnError() {
        var result = Compilation.run(processor, HEADER + """
                import ua.danyazero.obsession.api.list.*;
                record TaskData(int id, String data) { }
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State ReactiveList<TaskData> tasks;
                    public ReactiveView render() {
                        return div(tasks.each(TaskData::id, task -> div(Text.of("" + task))));
                    }
                }
                """);

        assertEquals(1, result.errors().size(), result.errors().toString());
        assertTrue(result.errors().getFirst().contains("OBS-VALUE-REF-BARE"), result.errors().toString());
    }

    @Test
    void listWithAnOwner_canBeShown_givenToAProp_andKeptInALocal_alsoAFieldOfAStateRecord() {
        var result = Compilation.run(processor, HEADER + """
                import ua.danyazero.obsession.api.list.*;
                record TaskData(int id, String data, ReactiveList<TaskData> subtasks) { }
                record Project(ReactiveList<TaskData> tasks) { }
                class Tasks implements ReactiveComponent {
                    ReactiveList<TaskData> tasks;
                    Tasks(ReactiveList<TaskData> tasks) { this.tasks = tasks; }
                    public ReactiveView render() {
                        return div(tasks.each(TaskData::id, task -> div(task.get().subtasks().each(TaskData::id, sub -> div()))));
                    }
                }
                class Seeded implements ReactiveComponent {
                    @State ReactiveList<TaskData> tasks;
                    Seeded(ReactiveList<TaskData> tasks) { this.tasks = tasks; }
                    public ReactiveView render() { return div(); }
                }
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State ReactiveList<TaskData> tasks;
                    @State Project project;
                    public ReactiveView render() {
                        var shown = tasks.reversed();
                        return div(new Tasks(shown), new Seeded(ReactiveList.of()), shown.each(TaskData::id, task -> div()),
                                project.tasks().each(TaskData::id, task -> div()), new Tasks(project.tasks()));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());
    }

    @Test
    void listWithoutAnOwner_isReported_inEach_inAProp_andInALocal_alsoAFieldOfARecordInAProp() {
        var result = Compilation.run(processor, HEADER + """
                import ua.danyazero.obsession.api.list.*;
                record TaskData(int id, String data) { }
                record Project(ReactiveList<TaskData> tasks) { }
                class Tasks implements ReactiveComponent {
                    ReactiveList<TaskData> tasks;
                    Tasks(ReactiveList<TaskData> tasks) { this.tasks = tasks; }
                    public ReactiveView render() { return div(); }
                }
                class ProjectView implements ReactiveComponent {
                    Project project;
                    ProjectView(Project project) { this.project = project; }
                    public ReactiveView render() { return div(project.tasks().each(TaskData::id, task -> div())); }
                }
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State Project project;
                    public ReactiveView render() {
                        var given = ReactiveList.<TaskData>of();
                        return div(
                                ReactiveList.<TaskData>of().each(TaskData::id, task -> div()),
                                new ProjectView(project),
                                new Tasks(ReactiveList.of()));
                    }
                }
                """);

        assertEquals(4, result.errors().size(), result.errors().toString());
        assertTrue(result.errors().stream().allMatch(it -> it.contains("OBS-VALUE-LIST-WITHOUT-OWNER")), result.errors().toString());
    }

    @Test
    void listOfAQuery_isShown_givenToAProp_andReadFromARecord() {
        var result = Compilation.run(processor, HEADER + """
                import ua.danyazero.obsession.api.list.*;
                import ua.danyazero.obsession.api.query.Query;
                record TaskData(int id, String data) { }
                record Found(ReactiveList<TaskData> tasks) { }
                interface Repo { ReactiveList<TaskData> all(); Found find(); }
                class Tasks implements ReactiveComponent {
                    ReactiveList<TaskData> tasks;
                    Tasks(ReactiveList<TaskData> tasks) { this.tasks = tasks; }
                    public ReactiveView render() { return div(tasks.each(TaskData::id, task -> div())); }
                }
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    final Query<ReactiveList<TaskData>> all = Query.of((Repo repo) -> repo.all());
                    final Query<Found> found = Query.of((Repo repo) -> repo.find());
                    public ReactiveView render() {
                        var shown = all.data();
                        return div(
                                shown.each(TaskData::id, task -> div()),
                                all.data().reversed().each(TaskData::id, task -> div()),
                                new Tasks(all.data()),
                                new Tasks(found.data().tasks()));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());
    }

    @Test
    void listWithARowComponentWithoutState_knowsTheFacetsThatTheComponentReads() {
        var result = Compilation.run(processor, HEADER + """
                import ua.danyazero.obsession.api.list.*;
                record TaskData(int id, String data) { }
                class Task implements ReactiveComponent {
                    Ref<TaskData> task;
                    Task(Ref<TaskData> task) { this.task = task; }
                    public ReactiveView render() {
                        return div(Text.of(task.isFirst() ? "first" : task.get().data()));
                    }
                }
                @ua.danyazero.obsession.api.Page(path = "/")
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

        assertEquals(Set.of("value", "position"), list.itemReads());
        assertTrue(list.tracksPosition());
    }

    @Test
    void listWithARowComponentWithState_tracksAllThatTheComponentCanRead() {
        var result = Compilation.run(processor, HEADER + """
                import ua.danyazero.obsession.api.list.*;
                record TaskData(int id, String data) { }
                class Task implements ReactiveComponent {
                    @State int clicks;
                    Ref<TaskData> task;
                    Task(Ref<TaskData> task) { this.task = task; }
                    public ReactiveView render() { return div(Text.of(task.index() + clicks)); }
                }
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State ReactiveList<TaskData> tasks;
                    public ReactiveView render() {
                        return div(tasks.each(TaskData::id, task -> new Task(task)));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());

        var links = processor.getLinks().get("Home");
        var list = assertInstanceOf(ListPlan.class,
                assertInstanceOf(ElementPlan.class, links.planOf("Home").roots().getFirst()).children().getFirst());
        var row = assertInstanceOf(BoundElement.class, links.planOf("Task").roots().getFirst());

        assertEquals(Set.of("value", "position"), list.itemReads());
        assertEquals(Set.of("prop:task#position", "state:clicks"), row.text().reactiveRefs());
    }

    @Test
    void actionOfARowComponentWithoutState_actsOnTheItemOfTheList() {
        var result = Compilation.run(processor, HEADER + """
                import ua.danyazero.obsession.api.list.*;
                record TaskData(int id, String data) { }
                class Task implements ReactiveComponent {
                    Ref<TaskData> task;
                    Task(Ref<TaskData> task) { this.task = task; }
                    public ReactiveView render() { return div(a -> a.onClick(() -> task.remove())); }
                }
                @ua.danyazero.obsession.api.Page(path = "/")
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
        var row = assertInstanceOf(BoundElement.class, list.row().roots().getFirst());
        var handler = assertInstanceOf(HandlerExpression.class, row.events().getFirst().handler());
        var action = assertInstanceOf(RefAction.class, handler.body());

        assertEquals(RefActionKind.REMOVE, action.kind());
        assertEquals(VariableKind.LOOP_ITEM, assertInstanceOf(VariableExpression.class, action.ref()).kind());
        assertEquals(Set.of(), list.itemReads());
    }

    @Test
    void rowWrittenAsAConstructorReference_isPlannedLikeTheLambdaThatCallsIt() {
        var result = Compilation.run(processor, HEADER + """
                import ua.danyazero.obsession.api.list.*;
                record TaskData(int id, String data) { }
                class Task implements ReactiveComponent {
                    @State int clicks;
                    Ref<TaskData> task;
                    Task(Ref<TaskData> task) { this.task = task; }
                    public ReactiveView render() { var seen = clicks; return div(Text.of(task.get().data())); }
                }
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State ReactiveList<TaskData> tasks;
                    public ReactiveView render() {
                        return div(tasks.each(TaskData::id, Task::new));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());

        var plan = processor.getLinks().get("Home").planOf("Home");
        var root = assertInstanceOf(ElementPlan.class, plan.roots().getFirst());
        var list = assertInstanceOf(ListPlan.class, root.children().getFirst());

        assertEquals(new ListKey.Field("id"), list.key());
        assertEquals("s$0", list.itemName());
        assertEquals(TypeRef.declared("", "TaskData"), list.itemType());
        assertEquals("Task", assertInstanceOf(RowComponent.class, list.row().roots().getFirst()).qualifiedName());
    }

    @Test
    void rowWrittenAsAReferenceThatIsNotAComponent_isReportedAsAnError() {
        var result = Compilation.run(processor, HEADER + """
                import ua.danyazero.obsession.api.list.*;
                record TaskData(int id, String data) { }
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State ReactiveList<TaskData> tasks;
                    static Element row(Ref<TaskData> task) { return div(); }
                    public ReactiveView render() {
                        return div(tasks.each(TaskData::id, Home::row));
                    }
                }
                """);

        assertEquals(1, result.errors().size(), result.errors().toString());
        assertTrue(result.errors().getFirst().contains("written Task::new"), result.errors().toString());
    }

    @Test
    void listFilledByALoader_isPlannedAsAList() {
        var result = Compilation.run(processor, HEADER + """
                import ua.danyazero.obsession.api.list.*;
                record TaskData(int id, String data) { }
                interface TaskService { java.util.List<TaskData> getTasks(); }
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State ReactiveList<TaskData> tasks;
                    @ua.danyazero.obsession.api.Load
                    void load(TaskService service) { tasks = ReactiveList.copyOf(service.getTasks()); }
                    public ReactiveView render() {
                        return div(tasks.each(TaskData::id, task -> div(Text.of(task.get().data()))));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());

        var plan = processor.getLinks().get("Home").planOf("Home");
        var root = assertInstanceOf(ElementPlan.class, plan.roots().getFirst());

        var list = assertInstanceOf(ListPlan.class, root.children().getFirst());

        assertEquals(new ListKey.Field("id"), list.key());
        assertEquals(TypeRef.declared("", "TaskData"), list.itemType());
    }

    @Test
    void listOfAQuery_hasTheItemTypeOfItsRoot() {
        var result = Compilation.run(processor, HEADER + """
                import ua.danyazero.obsession.api.list.*;
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    record Item(int id, boolean done) { }
                    @State ReactiveList<Item> items;
                    public ReactiveView render() {
                        return div(items.where(Item::done).each(Item::id, item -> div()));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());

        var plan = processor.getLinks().get("Home").planOf("Home");
        var root = assertInstanceOf(ElementPlan.class, plan.roots().getFirst());

        assertEquals(TypeRef.declared("", "Home.Item"), assertInstanceOf(ListPlan.class, root.children().getFirst()).itemType());
    }

    @Test
    void emptyViewOfAQuery_isAConditionOnASyntheticLocal_thatTheListReadsToo() {
        var result = Compilation.run(processor, HEADER + """
                import ua.danyazero.obsession.api.list.*;
                record Item(int id, boolean done) { }
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State ReactiveList<Item> items;
                    public ReactiveView render() {
                        return div(items.where(it -> !it.done()).sortedBy(Item::id).each(Item::id, item -> div(Text.of("x"))).empty(div(Text.of("No items"))));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());

        var plan = processor.getLinks().get("Home").planOf("Home");
        assertEquals(1, plan.locals().size());
        var local = plan.locals().getFirst();
        assertEquals("s$0", local.name());
        assertEquals(2, assertInstanceOf(ListQuery.class, local.value()).stages().size());

        var root = assertInstanceOf(ElementPlan.class, plan.roots().getFirst());
        var show = assertInstanceOf(ShowPlan.class, root.children().getFirst());
        var size = assertInstanceOf(ListSize.class, assertInstanceOf(BinaryExpression.class, show.condition()).left());
        assertEquals(new VariableExpression("s$0", VariableKind.DERIVED, size.list().position()), size.list());
        assertInstanceOf(ElementPlan.class, show.whenTrue().roots().getFirst());
        var list = assertInstanceOf(ListPlan.class, show.whenFalse().roots().getFirst());
        assertEquals(size.list(), list.source());
    }

    @Test
    void emptyViewOfAListThatIsNotAQuery_countsTheListItself_withoutALocal() {
        var result = Compilation.run(processor, HEADER + """
                import ua.danyazero.obsession.api.list.*;
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State ReactiveList<String> names;
                    public ReactiveView render() {
                        return div(names.each(name -> div(Text.of(name.get()))).empty(div(Text.of("No names"))));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());

        var plan = processor.getLinks().get("Home").planOf("Home");
        var show = assertInstanceOf(ShowPlan.class, assertInstanceOf(ElementPlan.class, plan.roots().getFirst()).children().getFirst());
        var size = assertInstanceOf(ListSize.class, assertInstanceOf(BinaryExpression.class, show.condition()).left());

        assertEquals(List.of(), plan.locals());
        assertEquals("names", assertInstanceOf(VariableExpression.class, assertInstanceOf(NonNull.class, size.list()).value()).name());
    }

    @Test
    void emptyViewsOfAComponent_getSyntheticNames_inTheOrderOfTheSource() {
        var result = Compilation.run(processor, HEADER + """
                import ua.danyazero.obsession.api.list.*;
                record Item(int id, boolean done) { }
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State ReactiveList<Item> items;
                    public ReactiveView render() {
                        return div(
                                items.reversed().each(Item::id, item -> div(Text.of("x"))).empty(div(Text.of("No items"))),
                                items.where(it -> !it.done()).each(Item::id, item -> div(Text.of("x"))).empty(div(Text.of("No items"))));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());

        var plan = processor.getLinks().get("Home").planOf("Home");
        assertEquals(List.of("s$0", "s$1"), plan.locals().stream().map(LocalPlan::name).toList());
    }

    @Test
    void listWithoutAKey_isKeyedByItsItem() {
        var result = Compilation.run(processor, HEADER + """
                import ua.danyazero.obsession.api.list.*;
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State ReactiveList<String> names;
                    public ReactiveView render() {
                        return div(names.each(name -> div(Text.of(name.get()))));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());

        var plan = processor.getLinks().get("Home").planOf("Home");
        var root = assertInstanceOf(ElementPlan.class, plan.roots().getFirst());
        var list = assertInstanceOf(ListPlan.class, root.children().getFirst());

        assertEquals(ListKey.ITEM, list.key());
        assertEquals("name", list.itemName());
    }

    @Test
    void listOfRecordsWithoutAKey_isReportedAsAnError() {
        var result = Compilation.run(processor, HEADER + """
                import ua.danyazero.obsession.api.list.*;
                record TaskData(int id, String data) { }
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State ReactiveList<TaskData> tasks;
                    public ReactiveView render() {
                        return div(tasks.each(task -> div()));
                    }
                }
                """);

        assertEquals(1, result.errors().size(), result.errors().toString());
        var error = result.errors().getFirst();
        assertTrue(error.contains("OBS-VIEW-EACH-KEY-TYPE: A key of a list cannot have the type TaskData"), error);
    }

    @Test
    void listOfNumbersWithoutAKey_isKeyedByItsItem() {
        var result = Compilation.run(processor, HEADER + """
                import ua.danyazero.obsession.api.list.*;
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State ReactiveList<Double> prices;
                    public ReactiveView render() {
                        return div(prices.each(price -> div()));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());

        var plan = processor.getLinks().get("Home").planOf("Home");
        var root = assertInstanceOf(ElementPlan.class, plan.roots().getFirst());
        assertEquals(ListKey.ITEM, assertInstanceOf(ListPlan.class, root.children().getFirst()).key());
    }

    @Test
    void keyThatIsADoubleComponent_isAccepted() {
        var result = Compilation.run(processor, HEADER + """
                import ua.danyazero.obsession.api.list.*;
                record TaskData(double id, String data) { }
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State ReactiveList<TaskData> tasks;
                    public ReactiveView render() {
                        return div(tasks.each(TaskData::id, task -> div()));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());

        var plan = processor.getLinks().get("Home").planOf("Home");
        var root = assertInstanceOf(ElementPlan.class, plan.roots().getFirst());
        assertEquals(new ListKey.Field("id"), assertInstanceOf(ListPlan.class, root.children().getFirst()).key());
    }

    @Test
    void itemWrittenAsTheKey_isReportedAsAnError_thatTellsToLeaveTheKeyOut() {
        var result = Compilation.run(processor, HEADER + """
                import ua.danyazero.obsession.api.list.*;
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State ReactiveList<String> names;
                    public ReactiveView render() {
                        return div(names.each(name -> name, name -> div()));
                    }
                }
                """);

        assertEquals(1, result.errors().size(), result.errors().toString());
        var error = result.errors().getFirst();
        assertTrue(error.contains("OBS-VIEW-EACH-KEY-UNSUPPORTED"), error);
        assertTrue(error.contains("write each without a key"), error);
    }

    @Test
    void keyThatIsARecordComponent_isReportedAsAnError() {
        var result = Compilation.run(processor, HEADER + """
                import ua.danyazero.obsession.api.list.*;
                record Id(int value) { }
                record TaskData(Id id, String data) { }
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State ReactiveList<TaskData> tasks;
                    public ReactiveView render() {
                        return div(tasks.each(TaskData::id, task -> div()));
                    }
                }
                """);

        assertEquals(1, result.errors().size(), result.errors().toString());
        var error = result.errors().getFirst();
        assertTrue(error.contains("OBS-VIEW-EACH-KEY-TYPE: A key of a list cannot have the type Id"), error);
    }
}
