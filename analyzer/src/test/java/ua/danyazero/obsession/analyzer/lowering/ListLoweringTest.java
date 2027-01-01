package ua.danyazero.obsession.analyzer.lowering;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.analyzer.Constructors;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.BinaryOperator;
import ua.danyazero.obsession.blueprint.ListStage;
import ua.danyazero.obsession.blueprint.NumericType;
import ua.danyazero.obsession.blueprint.VariableKind;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.*;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

public class ListLoweringTest {

    private static final String HEADER = """
            import ua.danyazero.obsession.api.State;
            import ua.danyazero.obsession.api.list.*;
            record TaskData(int id, String data, boolean done) { }
            class T {
                @State ReactiveList<TaskData> tasks;
                @State String filter;
                static boolean matches(TaskData task) { return true; }
                
                 record TaskData(int id, String data, boolean done, java.time.LocalDate day, java.time.Instant at,
                                            java.time.OffsetDateTime when, Thread.State state, Boolean open) { }
            """;

    private final Diagnostics diagnostics = mock(Diagnostics.class);

    @Test
    void where_becomesAQueryOfTheList_withThePredicateOverItsItem() throws Exception {
        var query = queryOf("tasks.where(t -> t.data().equals(filter))");
        var where = assertInstanceOf(ListStage.Where.class, query.stages().getFirst());

        assertEquals("tasks", assertInstanceOf(VariableExpression.class, assertInstanceOf(NonNull.class, query.root()).value()).name());
        assertEquals(new VariableExpression("t", VariableKind.LOCAL, where.item().position()), where.item());
        assertInstanceOf(StandardCall.class, where.predicate());
        assertEquals(Set.of("state:tasks", "state:filter"), query.reactiveRefs());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void where_neverChecksItsItem_butChecksAComponentOfIt() throws Exception {
        var where = assertInstanceOf(ListStage.Where.class, queryOf("tasks.where(t -> t.data().equals(filter))").stages().getFirst());

        var equals = assertInstanceOf(StandardCall.class, where.predicate());
        var data = assertInstanceOf(MemberExpression.class, assertInstanceOf(NonNull.class, equals.arguments().getFirst()).value());
        assertEquals("t", assertInstanceOf(VariableExpression.class, data.of()).name());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void where_takesAFieldOfTheItemAsAReference() throws Exception {
        var where = assertInstanceOf(ListStage.Where.class, queryOf("tasks.where(TaskData::done)").stages().getFirst());

        assertEquals(VariableKind.LOCAL, where.item().kind());
        assertEquals(new MemberExpression("done", where.item(), where.item().position()), where.predicate());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void where_checksAWrapperThatJavaUnboxes_givenAsALambdaOrAsAReference() throws Exception {
        var lambda = assertInstanceOf(ListStage.Where.class, queryOf("tasks.where(t -> t.open())").stages().getFirst());
        var reference = assertInstanceOf(ListStage.Where.class, queryOf("tasks.where(TaskData::open)").stages().getFirst());

        var fromLambda = assertInstanceOf(MemberExpression.class, assertInstanceOf(NonNull.class, lambda.predicate()).value());
        assertEquals(lambda.item().name(), assertInstanceOf(VariableExpression.class, fromLambda.of()).name());
        assertEquals("open", fromLambda.member());
        assertEquals(new NonNull(new MemberExpression("open", reference.item(), reference.item().position())), reference.predicate());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void count_takesAFieldOfTheItemAsAReference() throws Exception {
        var count = assertInstanceOf(ListSize.class, lower("tasks.count(TaskData::done)"));

        assertInstanceOf(ListStage.Where.class, assertInstanceOf(ListQuery.class, count.list()).stages().getFirst());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void sortedBy_takesTheFieldAsAReferenceOrAsALambda() throws Exception {
        assertEquals(List.of(new ListStage.SortedBy("data")), queryOf("tasks.sortedBy(TaskData::data)").stages());
        assertEquals(List.of(new ListStage.SortedBy("id")), queryOf("tasks.sortedBy(t -> t.id())").stages());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void chain_becomesOneQueryOfItsRoot_withTheStagesInTheOrderWritten() throws Exception {
        var query = queryOf("tasks.where(t -> t.done()).sortedBy(TaskData::data).reversed()");

        assertEquals("tasks", assertInstanceOf(VariableExpression.class, assertInstanceOf(NonNull.class, query.root()).value()).name());
        assertEquals(3, query.stages().size());
        assertInstanceOf(ListStage.Where.class, query.stages().get(0));
        assertEquals(new ListStage.SortedBy("data"), query.stages().get(1));
        assertEquals(ListStage.REVERSED, query.stages().get(2));
        verifyNoInteractions(diagnostics);
    }

    @Test
    void predicateThatIsNeitherAFieldNorALambdaWithAnExpression_isReported() throws Exception {
        stubErrors();

        assertSame(Expression.ERROR, lower("tasks.where(T::matches)"));
        assertSame(Expression.ERROR, lower("tasks.where(t -> { return t.done(); })"));
        verify(diagnostics, times(2)).error(any(), eq(ErrorCode.VALUE_LIST_PREDICATE_UNSUPPORTED), any(Object[].class));
    }

    @Test
    void predicateThatCannotBeLowered_reportsWhatItContains() throws Exception {
        stubErrors();

        assertSame(Expression.ERROR, lower("tasks.where(t -> matches(t))"));
        verify(diagnostics).error(any(), eq(ErrorCode.VALUE_FUNCTION_NOT_PUBLIC), any(Object[].class));
        verify(diagnostics, never()).error(any(), eq(ErrorCode.VALUE_LIST_PREDICATE_UNSUPPORTED), any(Object[].class));
    }

    @Test
    void orderThatIsNotAFieldOfTheItem_isReported() throws Exception {
        stubErrors();

        assertSame(Expression.ERROR, lower("tasks.sortedBy(t -> t.data().length())"));
        verify(diagnostics).error(any(), eq(ErrorCode.VALUE_LIST_SORT_UNSUPPORTED), any(Object[].class));
    }

    @Test
    void sortedBy_takesALocalDateAndAnInstant() throws Exception {
        assertEquals(List.of(new ListStage.SortedBy("day")), queryOf("tasks.sortedBy(TaskData::day)").stages());
        assertEquals(List.of(new ListStage.SortedBy("at")), queryOf("tasks.sortedBy(TaskData::at)").stages());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void orderOfATypeThatTheBrowserSortsAnotherWay_isReported() throws Exception {
        stubErrors();

        assertSame(Expression.ERROR, lower("tasks.sortedBy(TaskData::when)"));
        assertSame(Expression.ERROR, lower("tasks.sortedBy(t -> t.state())"));
        verify(diagnostics, times(2)).error(any(), eq(ErrorCode.VALUE_LIST_SORT_TYPE), any(Object[].class));
    }

    @Test
    void size_becomesTheSizeOfTheList_andDependsOnIt() throws Exception {
        var size = assertInstanceOf(ListSize.class, lower("tasks.size()"));

        assertEquals("tasks", assertInstanceOf(VariableExpression.class, assertInstanceOf(NonNull.class, size.list()).value()).name());
        assertEquals(Set.of("state:tasks"), size.reactiveRefs());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void sizeOfAQuery_isTheSizeAfterItsStages() throws Exception {
        var size = assertInstanceOf(ListSize.class, lower("tasks.where(t -> t.done()).size()"));

        assertEquals(1, assertInstanceOf(ListQuery.class, size.list()).stages().size());
    }

    @Test
    void toList_becomesASnapshotOfTheList_andDependsOnIt() throws Exception {
        var snapshot = assertInstanceOf(ListSnapshot.class, lower("tasks.where(t -> t.data().equals(filter)).toList()"));

        assertInstanceOf(NonNull.class, assertInstanceOf(ListQuery.class, snapshot.list()).root());
        assertEquals(Set.of("state:tasks", "state:filter"), snapshot.reactiveRefs());
        assertTrue(snapshot.isNeverNull());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void isEmpty_comparesTheSizeWithZero() throws Exception {
        var empty = assertInstanceOf(BinaryExpression.class, lower("tasks.isEmpty()"));

        assertEquals(BinaryOperator.EQUAL, empty.kind());
        assertInstanceOf(ListSize.class, empty.left());
        assertEquals(0, assertInstanceOf(LiteralExpression.class, empty.right()).value());
        assertEquals(Set.of("state:tasks"), empty.reactiveRefs());
    }

    @Test
    void count_isTheSizeOfTheListFilteredByItsPredicate() throws Exception {
        var count = assertInstanceOf(ListSize.class, lower("tasks.count(t -> t.data().equals(filter))"));
        var query = assertInstanceOf(ListQuery.class, count.list());

        assertEquals("tasks", assertInstanceOf(VariableExpression.class, assertInstanceOf(NonNull.class, query.root()).value()).name());
        assertInstanceOf(ListStage.Where.class, query.stages().getFirst());
        assertEquals(Set.of("state:tasks", "state:filter"), count.reactiveRefs());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void count_neverChecksItsItem_becauseAListNeverHoldsNull() throws Exception {
        var count = assertInstanceOf(ListSize.class, lower("tasks.count(t -> t.data().equals(filter))"));
        var where = assertInstanceOf(ListStage.Where.class, assertInstanceOf(ListQuery.class, count.list()).stages().getFirst());

        var equals = assertInstanceOf(StandardCall.class, where.predicate());
        var data = assertInstanceOf(MemberExpression.class, assertInstanceOf(NonNull.class, equals.arguments().getFirst()).value());
        assertInstanceOf(VariableExpression.class, data.of());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void sumOfInt_isAnIntSumOfTheValueOfEachItem_andReadsTheStateItUses() throws Exception {
        var sum = assertInstanceOf(ListSum.class, lower("tasks.sumOfInt(t -> t.id() * filter.length())"));

        assertEquals(NumericType.INT, sum.type());
        assertEquals("tasks", assertInstanceOf(VariableExpression.class, assertInstanceOf(NonNull.class, sum.list()).value()).name());
        assertEquals("t", sum.item().name());
        assertInstanceOf(ArithmeticResult.class, sum.value());
        assertEquals(Set.of("state:tasks", "state:filter"), sum.reactiveRefs());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void sumOfDouble_takesAComponentOfTheItemAsAReference() throws Exception {
        var sum = assertInstanceOf(ListSum.class, lower("tasks.where(t -> t.done()).sumOfDouble(TaskData::id)"));

        assertEquals(NumericType.DOUBLE, sum.type());
        assertInstanceOf(ListQuery.class, sum.list());
        assertEquals(new MemberExpression("id", sum.item(), sum.item().position()), sum.value());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void sum_checksAWrapperThatJavaUnboxes() throws Exception {
        var sum = assertInstanceOf(ListSum.class, lower("tasks.sumOfInt(t -> t.open() ? 1 : 0)"));

        var condition = assertInstanceOf(ConditionExpression.class, sum.value());
        assertInstanceOf(NonNull.class, condition.condition());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void sumWithAValueThatIsNotALambdaOrAComponent_isReported() throws Exception {
        stubErrors();

        assertSame(Expression.ERROR, lower("tasks.sumOfInt(t -> { return t.id(); })"));
        verify(diagnostics).error(any(), eq(ErrorCode.VALUE_LIST_SUM_UNSUPPORTED), any(Object[].class));
    }

    @Test
    void countWithAPredicateThatIsNotAField_isReported() throws Exception {
        stubErrors();

        assertSame(Expression.ERROR, lower("tasks.count(T::matches)"));
        verify(diagnostics).error(any(), eq(ErrorCode.VALUE_LIST_PREDICATE_UNSUPPORTED), any(Object[].class));
    }

    private ListQuery queryOf(String expression) throws Exception {
        return assertInstanceOf(ListQuery.class, lower(expression));
    }

    private void stubErrors() {
        when(diagnostics.error(any(), any(), any(Object[].class))).thenReturn(Expression.ERROR);
    }

    private Expression lower(String expression) throws Exception {
        var fx = JavacFixture.compile(HEADER + "    Object x = " + expression + ";\n}\n");
        var scope = fx.scopeOfInitializer("x");
        var literals = new LiteralLowering(fx.javac, diagnostics);
        var variables = new VariableLowering(fx.javac, literals, new Constructors(fx.javac), diagnostics);

        return new ValueLowering(fx.javac, variables, literals, diagnostics).lower(scope.path().getLeaf(), scope);
    }
}
