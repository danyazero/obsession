package ua.danyazero.obsession.analyzer.lowering.style;

import org.junit.jupiter.api.Test;

import ua.danyazero.obsession.analyzer.lowering.Concat;
import ua.danyazero.obsession.analyzer.lowering.style.Declarations.Case;
import ua.danyazero.obsession.analyzer.lowering.style.Declarations.Key;
import ua.danyazero.obsession.blueprint.LiteralKind;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.RuleScope;
import ua.danyazero.obsession.blueprint.VariableKind;
import ua.danyazero.obsession.blueprint.expression.ConditionExpression;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.LiteralExpression;
import ua.danyazero.obsession.blueprint.expression.VariableExpression;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DeclarationsTest {

    private static final RuleScope HOVER = new RuleScope.Pseudo(":hover", 1);
    private static final RuleScope GROUPED = new RuleScope.Grouped("card", ":hover", 2);

    private static final Key COLOR = new Key(RuleScope.PLAIN, "color");
    private static final Key BORDER = new Key(RuleScope.PLAIN, "border");
    private static final Key BORDER_WIDTH = new Key(RuleScope.PLAIN, "border-width");
    private static final Key BORDER_STYLE = new Key(RuleScope.PLAIN, "border-style");

    private static final Expression RED = literal("red");
    private static final Expression BLUE = literal("blue");
    private static final Expression GREEN = literal("green");

    private static final Expression FIRST = new VariableExpression("first", VariableKind.STATE, Position.NONE);
    private static final Expression SECOND = new VariableExpression("second", VariableKind.STATE, Position.NONE);

    private final Declarations root = new Declarations();

    @Test
    void newRoot_isRootAndEmpty() {
        assertTrue(root.isRoot());
        assertTrue(root.entries().isEmpty());
        assertTrue(root.markers().isEmpty());
        assertFalse(root.hasGroups());
    }

    @Test
    void branch_isNotRoot() {
        assertFalse(root.branch().isRoot());
    }

    @Test
    void set_storesValue() {
        root.set(COLOR, RED, List.of());

        assertEquals(RED, root.entries().get(COLOR));
    }

    @Test
    void set_sameKeyTwice_lastWins() {
        root.set(COLOR, RED, List.of());
        root.set(COLOR, BLUE, List.of());

        assertEquals(BLUE, root.entries().get(COLOR));
        assertEquals(1, root.entries().size());
    }

    @Test
    void set_recordsCoverageAsLonghandCount() {
        root.set(BORDER, RED, List.of("border-width", "border-style"));

        assertEquals(2, root.coverageOf("border"));
    }

    @Test
    void coverageOf_unknownProperty_isZero() {
        assertEquals(0, root.coverageOf("color"));
    }

    @Test
    void coverage_isSharedWithBranches() {
        var branch = root.branch();

        branch.set(BORDER, RED, List.of("border-width"));

        assertEquals(1, root.coverageOf("border"));
    }

    @Test
    void set_declaredLonghand_isNulledOut() {
        root.set(BORDER_WIDTH, RED, List.of());

        root.set(BORDER, BLUE, List.of("border-width", "border-style"));

        assertEquals(Concat.NULL, root.entries().get(BORDER_WIDTH));
        assertEquals(BLUE, root.entries().get(BORDER));
    }

    @Test
    void set_undeclaredLonghand_isNotAdded() {
        root.set(BORDER, BLUE, List.of("border-width", "border-style"));

        assertFalse(root.entries().containsKey(BORDER_WIDTH));
        assertFalse(root.entries().containsKey(BORDER_STYLE));
    }

    @Test
    void set_longhandDeclaredInParent_isNulledInBranch() {
        root.set(BORDER_WIDTH, RED, List.of());
        var branch = root.branch();

        branch.set(BORDER, BLUE, List.of("border-width"));

        assertEquals(Concat.NULL, branch.entries().get(BORDER_WIDTH));
        assertEquals(RED, root.entries().get(BORDER_WIDTH));
    }

    @Test
    void set_longhandInOtherScope_isLeftAlone() {
        var hoverWidth = new Key(HOVER, "border-width");
        root.set(hoverWidth, RED, List.of());

        root.set(BORDER, BLUE, List.of("border-width"));

        assertEquals(RED, root.entries().get(hoverWidth));
        assertFalse(root.entries().containsKey(BORDER_WIDTH));
    }

    @Test
    void declares_seesOwnAndParentKeys() {
        root.set(COLOR, RED, List.of());
        var branch = root.branch();
        branch.set(BORDER, BLUE, List.of());

        assertTrue(branch.declares(COLOR));
        assertTrue(branch.declares(BORDER));
        assertFalse(root.declares(BORDER));
    }

    @Test
    void branch_entriesExcludeParentValues() {
        root.set(COLOR, RED, List.of());

        assertTrue(root.branch().entries().isEmpty());
    }

    @Test
    void entries_areUnmodifiable() {
        assertThrows(UnsupportedOperationException.class, () -> root.entries().put(COLOR, RED));
    }

    @Test
    void mark_keepsInsertionOrderAndDeduplicates() {
        root.mark("b");
        root.mark("a");
        root.mark("b");

        assertEquals(List.of("b", "a"), List.copyOf(root.markers()));
    }

    @Test
    void markers_areUnmodifiable() {
        assertThrows(UnsupportedOperationException.class, () -> root.markers().add("x"));
    }

    @Test
    void hasGroups_trueWithMarker() {
        root.mark("card");

        assertTrue(root.hasGroups());
    }

    @Test
    void hasGroups_trueWithGroupedScope() {
        root.set(new Key(GROUPED, "color"), RED, List.of());

        assertTrue(root.hasGroups());
    }

    @Test
    void hasGroups_falseForPlainAndPseudoScopes() {
        root.set(COLOR, RED, List.of());
        root.set(new Key(HOVER, "color"), BLUE, List.of());

        assertFalse(root.hasGroups());
    }

    @Test
    void mergeConditional_valueOnlyWhenTrue_fallsBackToNull() {
        var whenTrue = root.branch();
        whenTrue.set(COLOR, RED, List.of());

        root.mergeConditional(FIRST, whenTrue, root.branch());

        assertEquals(new ConditionExpression(FIRST, RED, Concat.NULL, Position.NONE), root.entries().get(COLOR));
    }

    @Test
    void mergeConditional_valueOnlyWhenFalse_fallsBackToNull() {
        var whenFalse = root.branch();
        whenFalse.set(COLOR, RED, List.of());

        root.mergeConditional(FIRST, root.branch(), whenFalse);

        assertEquals(new ConditionExpression(FIRST, Concat.NULL, RED, Position.NONE), root.entries().get(COLOR));
    }

    @Test
    void mergeConditional_bothBranches_choosesBetweenThem() {
        var whenTrue = root.branch();
        whenTrue.set(COLOR, RED, List.of());
        var whenFalse = root.branch();
        whenFalse.set(COLOR, BLUE, List.of());

        root.mergeConditional(FIRST, whenTrue, whenFalse);

        assertEquals(new ConditionExpression(FIRST, RED, BLUE, Position.NONE), root.entries().get(COLOR));
    }

    @Test
    void mergeConditional_equalBranches_collapseWithoutCondition() {
        var whenTrue = root.branch();
        whenTrue.set(COLOR, RED, List.of());
        var whenFalse = root.branch();
        whenFalse.set(COLOR, RED, List.of());

        root.mergeConditional(FIRST, whenTrue, whenFalse);

        assertEquals(RED, root.entries().get(COLOR));
    }

    @Test
    void mergeConditional_missingBranch_fallsBackToCurrentValue() {
        root.set(COLOR, RED, List.of());
        var whenTrue = root.branch();
        whenTrue.set(COLOR, BLUE, List.of());

        root.mergeConditional(FIRST, whenTrue, root.branch());

        assertEquals(new ConditionExpression(FIRST, BLUE, RED, Position.NONE), root.entries().get(COLOR));
    }

    @Test
    void mergeConditional_branchEqualToCurrentValue_staysUnconditional() {
        root.set(COLOR, RED, List.of());
        var whenTrue = root.branch();
        whenTrue.set(COLOR, RED, List.of());

        root.mergeConditional(FIRST, whenTrue, root.branch());

        assertEquals(RED, root.entries().get(COLOR));
    }

    @Test
    void mergeConditional_constantTrueCondition_picksWhenTrue() {
        var whenTrue = root.branch();
        whenTrue.set(COLOR, RED, List.of());
        var whenFalse = root.branch();
        whenFalse.set(COLOR, BLUE, List.of());

        root.mergeConditional(new LiteralExpression(true, LiteralKind.BOOLEAN, Position.NONE), whenTrue, whenFalse);

        assertEquals(RED, root.entries().get(COLOR));
    }

    @Test
    void mergeConditional_constantFalseCondition_picksWhenFalse() {
        var whenTrue = root.branch();
        whenTrue.set(COLOR, RED, List.of());
        var whenFalse = root.branch();
        whenFalse.set(COLOR, BLUE, List.of());

        root.mergeConditional(new LiteralExpression(false, LiteralKind.BOOLEAN, Position.NONE), whenTrue, whenFalse);

        assertEquals(BLUE, root.entries().get(COLOR));
    }

    @Test
    void mergeConditional_currentValueInParentOfReceiver_isUsedAsFallback() {
        root.set(COLOR, RED, List.of());
        var middle = root.branch();
        var whenTrue = middle.branch();
        whenTrue.set(COLOR, BLUE, List.of());

        middle.mergeConditional(FIRST, whenTrue, middle.branch());

        assertEquals(new ConditionExpression(FIRST, BLUE, RED, Position.NONE), middle.entries().get(COLOR));
    }

    @Test
    void mergeConditional_keysOrderedWhenTrueThenOtherwise() {
        var whenTrue = root.branch();
        whenTrue.set(BORDER, RED, List.of());
        whenTrue.set(COLOR, RED, List.of());
        var whenFalse = root.branch();
        whenFalse.set(BORDER_WIDTH, BLUE, List.of());
        whenFalse.set(COLOR, BLUE, List.of());

        root.mergeConditional(FIRST, whenTrue, whenFalse);

        assertEquals(List.of(BORDER, COLOR, BORDER_WIDTH), List.copyOf(root.entries().keySet()));
    }

    @Test
    void mergeCases_chainsConditionsInOrder() {
        var first = root.branch();
        first.set(COLOR, RED, List.of());
        var second = root.branch();
        second.set(COLOR, BLUE, List.of());
        var otherwise = root.branch();
        otherwise.set(COLOR, GREEN, List.of());

        root.mergeCases(List.of(new Case(FIRST, first), new Case(SECOND, second)), otherwise);

        var expected = new ConditionExpression(FIRST, RED, new ConditionExpression(SECOND, BLUE, GREEN, Position.NONE), Position.NONE);
        assertEquals(expected, root.entries().get(COLOR));
    }

    @Test
    void mergeCases_caseWithoutKey_usesCurrentValue() {
        root.set(COLOR, RED, List.of());
        var first = root.branch();
        first.set(COLOR, BLUE, List.of());
        var second = root.branch();
        var otherwise = root.branch();
        otherwise.set(COLOR, GREEN, List.of());

        root.mergeCases(List.of(new Case(FIRST, first), new Case(SECOND, second)), otherwise);

        var expected = new ConditionExpression(FIRST, BLUE, new ConditionExpression(SECOND, RED, GREEN, Position.NONE), Position.NONE);
        assertEquals(expected, root.entries().get(COLOR));
    }

    @Test
    void mergeCases_noCases_takesOtherwise() {
        var otherwise = root.branch();
        otherwise.set(COLOR, GREEN, List.of());

        root.mergeCases(List.of(), otherwise);

        assertEquals(GREEN, root.entries().get(COLOR));
    }

    private static LiteralExpression literal(String value) {
        return new LiteralExpression(value, LiteralKind.STRING, Position.NONE);
    }

}
