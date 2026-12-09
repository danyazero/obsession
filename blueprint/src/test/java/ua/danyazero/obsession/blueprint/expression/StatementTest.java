package ua.danyazero.obsession.blueprint.expression;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.CatchClause;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.VariableKind;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class StatementTest {

    private static final VariableExpression SAVED = new VariableExpression("saved", VariableKind.LOCAL, Position.NONE);
    private static final VariableExpression DRAFT = new VariableExpression("draft", VariableKind.STATE, Position.NONE);
    private static final BlockExpression EMPTY = new BlockExpression(List.of(), Position.NONE);
    private static final CatchClause CATCH = new CatchClause(
            List.of("java.lang.Exception"), new VariableExpression("e", VariableKind.LOCAL, Position.NONE), EMPTY, Position.NONE);

    @Test
    void localDeclaration_mayHaveNoValue() {
        assertNull(new LocalDeclaration(SAVED, "app.Task", null, Position.NONE).value());
    }

    @Test
    void localDeclaration_ofAVariableThatIsNotLocal_isRejected() {
        assertThrows(IllegalArgumentException.class, () -> new LocalDeclaration(DRAFT, "java.lang.String", null, Position.NONE));
    }

    @Test
    void tryStatement_hasACatchClauseOrAFinallyBlock() {
        assertEquals(List.of(CATCH), new TryStatement(EMPTY, List.of(CATCH), null, Position.NONE).catches());
        assertEquals(EMPTY, new TryStatement(EMPTY, List.of(), EMPTY, Position.NONE).finallyBlock());
        assertThrows(IllegalArgumentException.class, () -> new TryStatement(EMPTY, List.of(), null, Position.NONE));
    }

    @Test
    void tryStatement_keepsACopyOfItsCatchClauses() {
        var catches = new ArrayList<>(List.of(CATCH));
        var statement = new TryStatement(EMPTY, catches, null, Position.NONE);

        catches.clear();

        assertEquals(List.of(CATCH), statement.catches());
    }

    @Test
    void catchClause_catchesAtLeastOneType_intoALocalVariable() {
        assertThrows(IllegalArgumentException.class, () -> new CatchClause(List.of(), SAVED, EMPTY, Position.NONE));
        assertThrows(IllegalArgumentException.class, () -> new CatchClause(List.of("java.lang.Exception"), DRAFT, EMPTY, Position.NONE));
    }
}
