package ua.danyazero.obsession.analyzer.lowering;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.analyzer.Owner;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.action.Action;
import ua.danyazero.obsession.blueprint.action.ActionResult;
import ua.danyazero.obsession.blueprint.action.ActionVariable;
import ua.danyazero.obsession.blueprint.action.CodePart.Text;
import ua.danyazero.obsession.blueprint.action.CodePart.Variable;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.type.PrimitiveKind;
import ua.danyazero.obsession.blueprint.type.TypeRef;

import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.VariableElement;
import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

public class ActionLoweringTest {

    private static final String NAMES = """
            package app;

            interface Repo { void save(String text); }
            interface Archive { void save(String text); }

            class T {
                String draft;
                String title;

                void first(Repo repo) { repo.save(draft); repo.save(draft); }
                void renamed(Repo other) { other.save(draft); }
                void otherArgument(Repo repo) { repo.save(title); }
                void otherDependency(Archive repo) { repo.save(draft); }
            }
            """;

    private static final String UNCOMPILABLE = """
            package app;

            interface Repo { void save(Object value); }

            class T<I> extends ClassLoader {
                private static final int LIMIT = 10;
                private record Draft(String title) { }

                I item;
                Draft draft;

                int size() { return 1; }

                void self(Repo repo) { repo.save(this); }
                void instanceMethod(Repo repo) { repo.save(size()); }
                void instanceMethodOfThis(Repo repo) { repo.save(this.size()); }
                void privateConstant(Repo repo) { repo.save(LIMIT); }
                void protectedOfAnotherPackage(Repo repo) { repo.save(registerAsParallelCapable()); }
                void privateTypeOfAnArgument(Repo repo) { repo.save(draft); }
                void typeParameter(Repo repo) { repo.save((I) item); }
                void anonymousClass(Repo repo) { repo.save(new Object() { }); }
                void localClass(Repo repo) { record Line(String text) { } var line = new Line("a"); repo.save(line); }
            }
            """;

    private static final String SOURCE = """
            package app;

            import static java.lang.Math.max;
            import ua.danyazero.obsession.api.list.Ref;
            import java.util.List;

            record Task(String title, Status status) { }
            enum Status { OPEN, DONE }
            interface TaskRepository {
                Task save(Task task);
                int count();
                int next();
                void saveAll(List<Task> tasks, int limit);
                void move(Task task, int index, boolean first, boolean last);
            }

            class T {
                static final int LIMIT = 10;
                static int saves;
                String draft;
                int count;
                Ref<Task> task;

                void expression(TaskRepository repo) {
                    String title = draft;
                    repo.save(new Task(title, Status.OPEN));
                }

                void declaration(TaskRepository repo) {
                    var saved = repo.save(new Task(this.draft, Status.DONE));
                }

                void assignment(TaskRepository repo) {
                    count = repo.count();
                }

                void compound(TaskRepository repo) {
                    this.count += repo.next();
                }

                void staticMembers(TaskRepository repo, List<String> titles) {
                    repo.saveAll(titles.stream().map(title -> new Task(title, Status.OPEN)).toList(), max(1, LIMIT));
                }

                void staticAssignment(TaskRepository repo) {
                    saves = repo.count();
                }

                void ref(TaskRepository repo) {
                    repo.move(task.get(), task.index(), task.isFirst(), task.isLast());
                }

                void condition(TaskRepository repo) {
                    if (repo.count() > 0) count = 0;
                }
            }
            """;

    private static final ActionVariable REPO = new ActionVariable("repo", TypeRef.declared("app", "TaskRepository"));

    @Test
    void expressionStatement_hasNoValue_andTakesTheFieldsAndTheLocalsFromTheBrowser() throws Exception {
        var action = copy("expression", 1);

        assertEquals(List.of(REPO), action.dependencies());
        assertEquals(List.of(new ActionVariable("title", TypeRef.declared("java.lang", "String"))), action.arguments());
        assertEquals(List.of(new Variable("repo"), new Text(".save(new app.Task("), new Variable("title"), new Text(", app.Status.OPEN))")),
                action.code());
        assertTrue(action.isStatement());
        assertEquals(ActionResult.NONE, action.result());
    }

    @Test
    void declaration_writesTheVariable_withTheValueOfItsInitializer() throws Exception {
        var action = copy("declaration", 0);

        assertEquals(new ActionResult.Written("saved"), action.result());
        assertEquals(TypeRef.declared("app", "Task"), action.valueType());
        assertEquals(List.of(new ActionVariable("draft", TypeRef.declared("java.lang", "String"))), action.arguments());
        assertEquals(List.of(new Variable("repo"), new Text(".save(new app.Task("), new Variable("draft"), new Text(", app.Status.DONE))")),
                action.code());
    }

    @Test
    void assignmentOfAField_writesTheField_withTheValueOfTheRightSide() throws Exception {
        var action = copy("assignment", 0);

        assertEquals(new ActionResult.Written("count"), action.result());
        assertEquals(new TypeRef.Primitive(PrimitiveKind.INT), action.valueType());
        assertEquals(List.of(), action.arguments());
        assertEquals(List.of(new Variable("repo"), new Text(".count()")), action.code());
    }

    @Test
    void compoundAssignment_readsAndWritesTheField() throws Exception {
        var action = copy("compound", 0);

        assertEquals(new ActionResult.Written("count"), action.result());
        assertEquals(List.of(new ActionVariable("count", new TypeRef.Primitive(PrimitiveKind.INT))), action.arguments());
        assertEquals(List.of(new Variable("count"), new Text(" += "), new Variable("repo"), new Text(".next()")), action.code());
    }

    @Test
    void staticMember_getsItsFullName_andALambdaParameterStaysAsItIs() throws Exception {
        var action = copy("staticMembers", 0);

        assertEquals(List.of(new ActionVariable("titles", TypeRef.declared("java.util", "List", TypeRef.declared("java.lang", "String")))), action.arguments());
        assertEquals(List.of(new Variable("repo"), new Text(".saveAll("), new Variable("titles"),
                new Text(".stream().map(title -> new app.Task(title, app.Status.OPEN)).toList(), java.lang.Math.max(1, app.T.LIMIT))")), action.code());
    }

    @Test
    void assignmentOfAStaticField_isCodeOnTheServer() throws Exception {
        var action = copy("staticAssignment", 0);

        assertTrue(action.isStatement());
        assertEquals(List.of(new Text("app.T.saves = "), new Variable("repo"), new Text(".count()")), action.code());
    }

    @Test
    void readsOfARef_areValuesFromTheBrowser() throws Exception {
        var action = copy("ref", 0);

        assertEquals(List.of(
                new ActionVariable("task", TypeRef.declared("app", "Task")),
                new ActionVariable("task$index", new TypeRef.Primitive(PrimitiveKind.INT)),
                new ActionVariable("task$first", new TypeRef.Primitive(PrimitiveKind.BOOLEAN)),
                new ActionVariable("task$last", new TypeRef.Primitive(PrimitiveKind.BOOLEAN))), action.arguments());
        assertEquals(List.of(new Variable("repo"), new Text(".move("), new Variable("task"), new Text(", "), new Variable("task$index"),
                new Text(", "), new Variable("task$first"), new Text(", "), new Variable("task$last"), new Text(")")), action.code());
    }

    @Test
    void statementThatIsNotAnExpressionOrADeclaration_isRefused() throws Exception {
        var thrown = assertThrows(IllegalArgumentException.class, () -> copy("condition", 0));

        assertEquals("A server statement is an expression or a declaration with a value, but it is IF", thrown.getMessage());
    }

    @Test
    void name_isTheNameOfTheHandler_andAHashOfTheAction() throws Exception {
        var name = named("first", 0);

        assertTrue(name.matches("first\\$[a-z][a-z2-7]{5}"), name);
        assertEquals(name, named("first", 1));
    }

    @Test
    void hash_doesNotChangeWithTheNameOfADependency_butChangesWithTheKeyOfAnArgument() throws Exception {
        var hash = hashOf(named("first", 0));

        assertEquals(hash, hashOf(named("renamed", 0)));
        assertNotEquals(hash, hashOf(named("otherArgument", 0)));
        assertNotEquals(hash, hashOf(named("otherDependency", 0)));
    }

    @Test
    void eachArgument_hasThePathOfItsFirstRead() throws Exception {
        var result = result("ref", 0);

        assertEquals("task.get()", result.reads().get("task").getLeaf().toString());
        assertEquals("task.index()", result.reads().get("task$index").getLeaf().toString());
        assertEquals("draft", result("declaration", 0).reads().get("draft").getLeaf().toString().replace("this.", ""));
    }

    @Test
    void thisInARun_isReported() throws Exception {
        verify(reported("self", 0)).error(any(), eq(ErrorCode.STMT_RUN_THIS), eq("this"));
    }

    @Test
    void methodOfTheComponentInARun_isReported() throws Exception {
        verify(reported("instanceMethod", 0)).error(any(), eq(ErrorCode.STMT_RUN_INSTANCE_METHOD), eq("size"));
        verify(reported("instanceMethodOfThis", 0)).error(any(), eq(ErrorCode.STMT_RUN_INSTANCE_METHOD), eq("size"));
    }

    @Test
    void privateMemberOrProtectedMemberOfAnotherPackageInARun_isReported() throws Exception {
        verify(reported("privateConstant", 0)).error(any(), eq(ErrorCode.STMT_RUN_HIDDEN_MEMBER), eq("LIMIT"));
        verify(reported("protectedOfAnotherPackage", 0))
                .error(any(), eq(ErrorCode.STMT_RUN_HIDDEN_MEMBER), eq("registerAsParallelCapable"));
    }

    @Test
    void privateTypeOfAnArgument_isReported() throws Exception {
        verify(reported("privateTypeOfAnArgument", 0)).error(any(), eq(ErrorCode.STMT_RUN_HIDDEN_MEMBER), eq("Draft"));
    }

    @Test
    void typeParameterInARun_isReported() throws Exception {
        verify(reported("typeParameter", 0)).error(any(), eq(ErrorCode.STMT_RUN_TYPE_PARAMETER), eq("I"));
    }

    @Test
    void anonymousOrLocalClassInARun_isReported() throws Exception {
        verify(reported("anonymousClass", 0)).error(any(), eq(ErrorCode.STMT_RUN_LOCAL_CLASS), eq("new Object"));
        verify(reported("localClass", 2)).error(any(), eq(ErrorCode.STMT_RUN_LOCAL_CLASS), eq("Line"));
    }

    private static Diagnostics reported(String method, int index) throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var fx = JavacFixture.compile(UNCOMPILABLE);
        var statement = fx.statementOf(method, index);
        var handler = (ExecutableElement) fx.javac.elementOf(statement.getParentPath().getParentPath());
        var scope = new Scope(new Owner("app.T", true), statement).insideHandler(new HashSet<>(handler.getParameters()));

        assertTrue(ActionLowering.lower(fx.javac, diagnostics, method, scope).isEmpty());

        return diagnostics;
    }

    private static String named(String method, int index) throws Exception {
        var fx = JavacFixture.compile(NAMES);
        var statement = fx.statementOf(method, index);
        var handler = (ExecutableElement) fx.javac.elementOf(statement.getParentPath().getParentPath());

        var scope = new Scope(new Owner("app.T", true), statement).insideHandler(new HashSet<>(handler.getParameters()));

        return ActionLowering.lower(fx.javac, mock(Diagnostics.class), method, scope).orElseThrow().action().name();
    }

    private static String hashOf(String name) {
        return name.substring(name.indexOf('$') + 1);
    }

    private static Action copy(String method, int index) throws Exception {
        return result(method, index).action();
    }

    private static CopiedAction result(String method, int index) throws Exception {
        var fx = JavacFixture.compile(SOURCE);
        var statement = fx.statementOf(method, index);
        var handler = (ExecutableElement) fx.javac.elementOf(statement.getParentPath().getParentPath());
        var dependencies = new HashSet<VariableElement>();
        for (var parameter : handler.getParameters()) {
            if (parameter.getSimpleName().contentEquals("repo")) dependencies.add(parameter);
        }

        var scope = new Scope(new Owner("app.T", true), statement).insideHandler(dependencies);

        return ActionLowering.lower(fx.javac, mock(Diagnostics.class), method, scope).orElseThrow();
    }
}
