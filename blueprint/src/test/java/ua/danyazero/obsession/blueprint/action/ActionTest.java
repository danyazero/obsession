package ua.danyazero.obsession.blueprint.action;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.action.CodePart.Text;
import ua.danyazero.obsession.blueprint.action.CodePart.Variable;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ActionTest {

    private static final Position AT = new Position(12, 9);
    private static final ActionVariable REPOSITORY = new ActionVariable("repository", "app.TaskRepository");
    private static final ActionVariable TITLE = new ActionVariable("title", "java.lang.String");
    private static final List<CodePart> SAVE = List.of(
            new Variable("repository"), new Text(".save(new app.Task("), new Variable("title"), new Text("))"));

    @Test
    void content_hasNoNameNoPositionAndNoKeyOfADependency_butHasTheKeyOfAnArgument() {
        var action = new Action("add", AT, List.of(REPOSITORY), List.of(TITLE), SAVE, null, ActionResult.NONE);
        var repo = List.<CodePart>of(new Variable("repo"), new Text(".save(new app.Task("), new Variable("title"), new Text("))"));
        var text = List.<CodePart>of(new Variable("repository"), new Text(".save(new app.Task("), new Variable("text"), new Text("))"));

        assertEquals(action.content(), new Action("save", Position.NONE, List.of(new ActionVariable("repo", "app.TaskRepository")), List.of(TITLE), repo, null, ActionResult.NONE).content());
        assertNotEquals(action.content(), new Action("add", AT, List.of(REPOSITORY), List.of(new ActionVariable("text", "java.lang.String")), text, null, ActionResult.NONE).content());
    }

    @Test
    void action_keepsCopiesOfItsLists() {
        var arguments = new ArrayList<>(List.of(TITLE));
        var action = new Action("add", AT, List.of(REPOSITORY), arguments, statement(SAVE), null, ActionResult.NONE);

        arguments.clear();

        assertEquals(List.of(TITLE), action.arguments());
    }

    @Test
    void expressionStatement_isAnActionWithoutAValue() {
        var action = new Action("add", AT, List.of(REPOSITORY), List.of(TITLE), statement(SAVE), null, ActionResult.NONE);

        assertTrue(action.isStatement());
    }

    @Test
    void declaration_writesItsValueByTheKeyOfTheVariable() {
        var written = new ActionResult.Written("saved");

        var action = new Action("add", AT, List.of(REPOSITORY), List.of(TITLE), SAVE, "app.Task", written);

        assertFalse(action.isStatement());
        assertEquals(written, action.result());
    }

    @Test
    void compoundAssignment_readsAndWritesTheSameVariable() {
        var count = new ActionVariable("count", "int");
        var code = List.<CodePart>of(new Variable("count"), new Text(" += "), new Variable("repository"), new Text(".next()"));

        var action = new Action("click", AT, List.of(REPOSITORY), List.of(count), code, "int", new ActionResult.Written("count"));

        assertEquals(List.of(count), action.arguments());
    }

    @Test
    void condition_returnsAValue() {
        var code = List.<CodePart>of(new Variable("repository"), new Text(".exists("), new Variable("title"), new Text(")"));

        var action = new Action("click.3", AT, List.of(REPOSITORY), List.of(TITLE), code, "boolean", ActionResult.VALUE);

        assertEquals(ActionResult.VALUE, action.result());
    }

    @Test
    void action_withoutADependency_isRefused() {
        var thrown = assertThrows(IllegalArgumentException.class, () -> new Action("add", AT, List.of(), List.of(TITLE),
                statement(List.of(new Variable("title"))), null, ActionResult.NONE));

        assertEquals("The action add uses at least one dependency", thrown.getMessage());
    }

    @Test
    void action_withoutCode_isRefused() {
        var thrown = assertThrows(IllegalArgumentException.class, () -> new Action("add", AT, List.of(REPOSITORY),
                List.of(), List.of(), null, ActionResult.NONE));

        assertEquals("The action add has code", thrown.getMessage());
    }

    @Test
    void statement_withAResult_isRefused() {
        var thrown = assertThrows(IllegalArgumentException.class, () -> new Action("add", AT, List.of(REPOSITORY),
                List.of(TITLE), statement(SAVE), null, ActionResult.VALUE));

        assertEquals("The action add is a statement, so it has no result", thrown.getMessage());
    }

    @Test
    void voidValue_isRefused() {
        var thrown = assertThrows(IllegalArgumentException.class, () -> new Action("add", AT, List.of(REPOSITORY),
                List.of(TITLE), SAVE, "void", ActionResult.VALUE));

        assertEquals("The value of the action add is not void", thrown.getMessage());
    }

    @Test
    void argument_withTheKeyOfADependency_isRefused() {
        var thrown = assertThrows(IllegalArgumentException.class, () -> new Action("add", AT, List.of(REPOSITORY),
                List.of(new ActionVariable("repository", "int")), statement(SAVE), null, ActionResult.NONE));

        assertEquals("The action add has the variable repository two times", thrown.getMessage());
    }

    @Test
    void writtenDependency_isRefused() {
        var thrown = assertThrows(IllegalArgumentException.class, () -> new Action("add", AT, List.of(REPOSITORY),
                List.of(TITLE), SAVE, "app.TaskRepository", new ActionResult.Written("repository")));

        assertEquals("The action add writes its dependency repository", thrown.getMessage());
    }

    @Test
    void variable_thatIsNotAParameter_isRefused() {
        var thrown = assertThrows(IllegalArgumentException.class, () -> new Action("add", AT, List.of(REPOSITORY),
                List.of(), statement(SAVE), null, ActionResult.NONE));

        assertEquals("The action add uses the unknown variable title", thrown.getMessage());
    }

    @Test
    void emptyText_isRefused() {
        assertThrows(IllegalArgumentException.class, () -> new Text(""));
    }

    private static List<CodePart> statement(List<CodePart> expression) {
        var parts = new ArrayList<>(expression);
        parts.add(new Text(";"));
        return parts;
    }
}
