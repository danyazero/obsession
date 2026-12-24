package ua.danyazero.obsession.generator.java;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.action.Action;
import ua.danyazero.obsession.blueprint.action.ActionResult;
import ua.danyazero.obsession.blueprint.action.ActionVariable;
import ua.danyazero.obsession.blueprint.action.CodePart;
import ua.danyazero.obsession.blueprint.action.CodePart.Text;
import ua.danyazero.obsession.blueprint.action.CodePart.Variable;
import ua.danyazero.obsession.blueprint.type.PrimitiveKind;
import ua.danyazero.obsession.blueprint.type.TypeRef;
import ua.danyazero.obsession.blueprint.type.WildcardBound;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class JavaActionsTest {

    private static final Position AT = new Position(12, 9);
    private static final ActionVariable REPOSITORY = new ActionVariable("repository", TypeRef.declared("app", "TaskRepository"));
    private static final ActionVariable TITLE = new ActionVariable("title", TypeRef.declared("java.lang", "String"));

    @Test
    void eachFormOfAnAction_hasItsMethodAndItsInvoker() {
        var save = new Action("add$412", AT, List.of(REPOSITORY), List.of(TITLE),
                List.of(new Variable("repository"), new Text(".save(new app.Task("), new Variable("title"), new Text("))")),
                null, ActionResult.NONE);
        var exists = new Action("add$530", AT, List.of(REPOSITORY), List.of(TITLE),
                List.of(new Variable("repository"), new Text(".exists("), new Variable("title"), new Text(")")),
                new TypeRef.Primitive(PrimitiveKind.BOOLEAN), ActionResult.VALUE);
        var count = new Action("lambda$1033", AT, List.of(REPOSITORY), List.of(new ActionVariable("count", new TypeRef.Primitive(PrimitiveKind.INT))),
                List.of(new Variable("count"), new Text(" += "), new Variable("repository"), new Text(".next()")),
                new TypeRef.Primitive(PrimitiveKind.INT), new ActionResult.Written("count"));

        assertEquals("""
                package app;

                import java.util.Map;
                import ua.danyazero.obsession.runtime.Actions;
                import ua.danyazero.obsession.runtime.Arguments;
                import ua.danyazero.obsession.runtime.Dependencies;
                import ua.danyazero.obsession.runtime.Invoker;
                import ua.danyazero.obsession.runtime.RunResult;

                public final class Home$$Actions implements Actions {

                    public Home$$Actions() { }

                    @Override
                    public Map<String, Invoker> invokers() {
                        return Map.ofEntries(
                                Map.entry("add$412", Home$$Actions::add$412$invoke),
                                Map.entry("add$530", Home$$Actions::add$530$invoke),
                                Map.entry("lambda$1033", Home$$Actions::lambda$1033$invoke));
                    }

                    private static void add$412(TaskRepository repository$, String title$) throws Exception {
                        repository$.save(new app.Task(title$));
                    }

                    private static RunResult add$412$invoke(Arguments args, Dependencies dependencies) throws Exception {
                        add$412(dependencies.get(TaskRepository.class), args.get("title", String.class));
                        return RunResult.NONE;
                    }

                    private static boolean add$530(TaskRepository repository$, String title$) throws Exception {
                        return repository$.exists(title$);
                    }

                    private static RunResult add$530$invoke(Arguments args, Dependencies dependencies) throws Exception {
                        return new RunResult.Value(add$530(dependencies.get(TaskRepository.class), args.get("title", String.class)));
                    }

                    private static int lambda$1033(TaskRepository repository$, int count$) throws Exception {
                        return count$ += repository$.next();
                    }

                    private static RunResult lambda$1033$invoke(Arguments args, Dependencies dependencies) throws Exception {
                        return new RunResult.Written("count", lambda$1033(dependencies.get(TaskRepository.class), args.get("count", int.class)));
                    }
                }
                """, JavaActions.print("app.Home", List.of(save, exists, count)));
    }

    @Test
    void genericArgument_isReadWithAConstantType_andAGenericDependencyByItsClass() {
        var tasks = new ActionVariable("tasks", TypeRef.reactiveList(TypeRef.declared("app", "Task")));
        var groups = new ActionVariable("groups", TypeRef.declared("java.util", "Map", TypeRef.declared("java.lang", "String"), TypeRef.declared("java.util", "List", new TypeRef.Wildcard(WildcardBound.EXTENDS, TypeRef.declared("app", "Task")))));
        var rows = new ActionVariable("rows", new TypeRef.Array(TypeRef.declared("app", "Task")));
        var action = new Action("add$412", AT, List.of(new ActionVariable("repository", TypeRef.declared("app", "Repository", TypeRef.declared("app", "Task")))),
                List.of(tasks, groups, rows),
                List.of(new Variable("repository"), new Text(".save("), new Variable("tasks"), new Text(", "),
                        new Variable("groups"), new Text(", "), new Variable("rows"), new Text(")")),
                null, ActionResult.NONE);

        var java = JavaActions.print("app.Home", List.of(action));

        assertTrue(java.contains("private static final Type C0 = Types.of(ReactiveList.class, Task.class);"), java);
        assertTrue(java.contains("private static final Type C1 = Types.of(Map.class, String.class, Types.of(List.class, Task.class));"), java);
        assertTrue(java.contains("add$412(dependencies.get(Repository.class), args.get(\"tasks\", C0), args.get(\"groups\", C1), args.get(\"rows\", Task[].class));"), java);
        assertTrue(java.contains("private static void add$412(Repository<Task> repository$, ReactiveList<Task> tasks$, Map<String, List<? extends Task>> groups$, Task[] rows$)"), java);
    }

    @Test
    void sameGenericType_hasOneConstant() {
        var first = new ActionVariable("first", TypeRef.declared("java.util", "List", TypeRef.declared("app", "Task")));
        var second = new ActionVariable("second", TypeRef.declared("java.util", "List", TypeRef.declared("app", "Task")));
        var action = new Action("add$412", AT, List.of(REPOSITORY), List.of(first, second),
                List.of(new Variable("repository"), new Text(".save("), new Variable("first"), new Text(", "), new Variable("second"), new Text(")")),
                null, ActionResult.NONE);

        var java = JavaActions.print("app.Home", List.of(action));

        assertTrue(java.contains("args.get(\"first\", C0), args.get(\"second\", C0)"), java);
        assertFalse(java.contains("C1"), java);
    }

    @Test
    void codeOnSeveralLines_keepsItsOwnIndentation() {
        var code = List.<CodePart>of(new Variable("repository"), new Text("""
                .saveAll(java.util.stream.Stream.of("a", "b")
                                .map(it -> {
                                    return it.strip();
                                })
                                .toList())"""));
        var action = new Action("add$412", AT, List.of(REPOSITORY), List.of(), code, null, ActionResult.NONE);

        var java = JavaActions.print("app.Home", List.of(action));

        assertTrue(java.contains("""
                    private static void add$412(TaskRepository repository$) throws Exception {
                        repository$.saveAll(java.util.stream.Stream.of("a", "b")
                        .map(it -> {
                            return it.strip();
                        })
                        .toList());
                    }
                """), java);
    }

    @Test
    void componentInTheUnnamedPackage_hasItsActionsThere() {
        var action = new Action("add$412", AT, List.of(REPOSITORY), List.of(),
                List.of(new Variable("repository"), new Text(".clear()")), null, ActionResult.NONE);

        var java = JavaActions.print("Home", List.of(action));

        assertTrue(java.startsWith("import app.TaskRepository;"), java);
        assertTrue(java.contains("public final class Home$$Actions implements Actions {"), java);
        assertTrue(java.contains("Map.entry(\"add$412\", Home$$Actions::add$412$invoke));"), java);
    }

    @Test
    void componentWithoutActions_orWithTheSameActionTwice_isRefused() {
        var action = new Action("add$412", AT, List.of(REPOSITORY), List.of(),
                List.of(new Variable("repository"), new Text(".clear()")), null, ActionResult.NONE);

        assertThrows(IllegalArgumentException.class, () -> JavaActions.print("app.Home", List.of()));
        assertThrows(IllegalArgumentException.class, () -> JavaActions.print("app.Home", List.of(action, action)));
    }

    @Test
    void genericArrayArgument_isRefused() {
        var action = new Action("add$412", AT, List.of(REPOSITORY), List.of(new ActionVariable("lists", new TypeRef.Array(TypeRef.declared("java.util", "List", TypeRef.declared("app", "Task"))))),
                List.of(new Variable("repository"), new Text(".save("), new Variable("lists"), new Text(")")), null, ActionResult.NONE);

        assertThrows(IllegalArgumentException.class, () -> JavaActions.print("app.Home", List.of(action)));
    }
}
