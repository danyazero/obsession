package ua.danyazero.obsession.blueprint.expression;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.LiteralKind;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.RunArgument;
import ua.danyazero.obsession.blueprint.RunWrite;
import ua.danyazero.obsession.blueprint.VariableKind;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class ServerRunTest {

    private static final VariableExpression SAVED = new VariableExpression("saved", VariableKind.LOCAL, Position.NONE);
    private static final VariableExpression DRAFT = new VariableExpression("draft", VariableKind.STATE, Position.NONE);
    private static final RunArgument TITLE = new RunArgument("title", DRAFT);

    private static ServerRun run(List<RunArgument> arguments, List<RunWrite> writes) {
        return new ServerRun("app.Notes", "add", 0, 0, arguments, writes, false, Position.NONE);
    }

    @Test
    void writesOnlyStateABoundFieldOrALocalVariable() {
        var value = new VariableExpression("value", VariableKind.BOUND, Position.NONE);
        assertEquals(SAVED, new RunWrite("saved", SAVED).target());
        assertEquals(DRAFT, new RunWrite("draft", DRAFT).target());
        assertEquals(value, new RunWrite("value", value).target());
        for (var kind : List.of(VariableKind.PROP, VariableKind.FIELD, VariableKind.LOOP_ITEM, VariableKind.EVENT)) {
            var target = new VariableExpression("x", kind, Position.NONE);
            assertThrows(IllegalArgumentException.class, () -> new RunWrite("x", target));
        }
    }

    @Test
    void hasEachArgumentAndEachWrittenKeyOnce() {
        var other = new RunArgument("title", new LiteralExpression("Milk", LiteralKind.STRING, Position.NONE));

        assertThrows(IllegalArgumentException.class, () -> run(List.of(TITLE, other), List.of()));
        assertThrows(IllegalArgumentException.class, () -> run(List.of(), List.of(new RunWrite("saved", SAVED), new RunWrite("saved", DRAFT))));
    }

    @Test
    void mayReadAndWriteTheSameKey() {
        var count = new VariableExpression("count", VariableKind.STATE, Position.NONE);

        assertDoesNotThrow(() -> run(List.of(new RunArgument("count", count)), List.of(new RunWrite("count", count))));
    }

    @Test
    void hasAPlaceInARequestThatIsNotNegative() {
        assertThrows(IllegalArgumentException.class, () -> new ServerRun("app.Notes", "add", -1, 0, List.of(), List.of(), false, Position.NONE));
        assertThrows(IllegalArgumentException.class, () -> new ServerRun("app.Notes", "add", 0, -1, List.of(), List.of(), false, Position.NONE));
    }

    @Test
    void keepsACopyOfItsLists() {
        var arguments = new ArrayList<>(List.of(TITLE));
        var writes = new ArrayList<>(List.of(new RunWrite("saved", SAVED)));
        var run = run(arguments, writes);

        arguments.clear();
        writes.clear();

        assertEquals(List.of(TITLE), run.arguments());
        assertEquals(List.of(new RunWrite("saved", SAVED)), run.writes());
    }
}
