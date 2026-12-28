package ua.danyazero.obsession.analyzer.lowering;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.FieldSource;
import org.junit.jupiter.params.provider.ValueSource;
import ua.danyazero.obsession.analyzer.Lowerings;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.QueryField;
import ua.danyazero.obsession.blueprint.RefFacet;
import ua.danyazero.obsession.blueprint.RunArgument;
import ua.danyazero.obsession.blueprint.StateField;
import ua.danyazero.obsession.blueprint.VariableKind;
import ua.danyazero.obsession.blueprint.action.ActionResult;
import ua.danyazero.obsession.blueprint.action.ActionVariable;
import ua.danyazero.obsession.blueprint.action.CodePart.Text;
import ua.danyazero.obsession.blueprint.action.CodePart.Variable;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.NonNull;
import ua.danyazero.obsession.blueprint.expression.QueryData;
import ua.danyazero.obsession.blueprint.expression.RefRead;
import ua.danyazero.obsession.blueprint.expression.VariableExpression;
import ua.danyazero.obsession.blueprint.type.PrimitiveKind;
import ua.danyazero.obsession.blueprint.type.TypeRef;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

public class QueryLoweringTest {

    private static final TypeRef STRING = TypeRef.declared("java.lang", "String");

    private final Diagnostics diagnostics = mock(Diagnostics.class);

    @Test
    void query_isAnActionOfTheComponent_withTheErasedTypesOfItsDependencies_andTheTypeOfItsValue() throws Exception {
        var lowered = lower("""
                @State String text = "";
                final Query<ReactiveList<String>> found = Query.of((Repo<String> repo, Clock clock) -> ReactiveList.copyOf(repo.find(clock, text, LIMIT)));
                """);

        var action = lowered.actions().getFirst();
        assertEquals(List.of(new ActionVariable("repo", TypeRef.declared("app", "Repo", STRING)), new ActionVariable("clock", TypeRef.declared("java.time", "Clock"))), action.dependencies());
        assertEquals(List.of(new ActionVariable("text", STRING)), action.arguments());
        assertEquals(List.of(new Text("ua.danyazero.obsession.api.list.ReactiveList.copyOf("), new Variable("repo"), new Text(".find("), new Variable("clock"),
                new Text(", "), new Variable("text"), new Text(", app.T.LIMIT))")), action.code());
        assertEquals(TypeRef.reactiveList(STRING), action.valueType());
        assertEquals(ActionResult.VALUE, action.result());
        assertTrue(action.name().startsWith("found$"), action.name());

        var query = queryOf(lowered);
        assertEquals(new QueryField("found", TypeRef.reactiveList(STRING), action.name(), List.of("app.Repo", "java.time.Clock"), query.arguments(), 0, null), query);
        verifyNoInteractions(diagnostics);
    }

    @Test
    void inputs_areTheStateThePropsAndTheRefsThatTheLambdaReads_alsoWhenTheViewDoesNotReadThem() throws Exception {
        var lowered = lower("""
                @State String text = "";
                @Bound String filter;
                long id;
                Ref<Item> item;
                T(String filter, long id, Ref<Item> item) { this.filter = filter; this.id = id; this.item = item; }
                final Query<Integer> found = Query.of((Repo<String> repo) -> repo.count(text, this.filter, id, item.get().title()));
                """);

        var arguments = queryOf(lowered).arguments();
        assertEquals(List.of("text", "filter", "id", "item"), arguments.stream().map(RunArgument::key).toList());
        assertEquals(List.of(VariableKind.STATE, VariableKind.BOUND, VariableKind.REACTIVE_PROP),
                arguments.stream().limit(3).map(it -> ((VariableExpression) it.value()).kind()).toList());
        assertEquals(RefFacet.VALUE, assertInstanceOf(RefRead.class, arguments.getLast().value()).facet());
        assertEquals(TypeRef.declared("java.lang", "Integer"), queryOf(lowered).type());
        assertEquals(new TypeRef.Primitive(PrimitiveKind.INT), lowered.actions().getFirst().valueType());
        assertEquals(List.of("text"), LoweredUnits.componentOf(lowered).state().stream().map(StateField::name).toList());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void valueType_isTheOneThatTheChainMakes_alsoWhenTheFieldHasAWildcard() throws Exception {
        var lowered = lower("final Query<? extends ReactiveList<String>> found = Query.of((Repo<String> repo) -> ReactiveList.copyOf(repo.all()));");

        assertEquals(TypeRef.reactiveList(STRING), queryOf(lowered).type());
    }

    @ParameterizedTest
    @CsvSource({"'\"300ms\"', 300", "'\"2s\"', 2000", "PAUSE, 250", "'\"999999s\"', 999999000"})
    void debounce_isAConstantInMilliseconds(String pause, int millis) throws Exception {
        var lowered = lower("static final String PAUSE = \"250ms\"; final Query<String> found = Query.of((Repo<String> repo) -> repo.one()).debounce(" + pause + ");");

        assertEquals(millis, queryOf(lowered).debounceMillis());
        assertNull(queryOf(lowered).enabled());
        verifyNoInteractions(diagnostics);
    }

    @ParameterizedTest
    @ValueSource(strings = {".enabled(() -> open).debounce(\"1s\")", ".debounce(\"1s\").enabled(() -> open)"})
    void enabled_isAValueOfTheComponent_andTheOrderOfTheSettingsIsFree(String settings) throws Exception {
        var lowered = lower("@State boolean open; final Query<ReactiveList<String>> found = Query.of((Repo<String> repo) -> ReactiveList.copyOf(repo.all()))" + settings + ";");

        var query = queryOf(lowered);
        assertEquals(1000, query.debounceMillis());
        assertEquals(VariableKind.STATE, assertInstanceOf(VariableExpression.class, query.enabled()).kind());
        assertEquals(TypeRef.reactiveList(STRING), query.type());
        assertEquals(List.of(), query.arguments());
        assertEquals(List.of("open"), LoweredUnits.componentOf(lowered).state().stream().map(StateField::name).toList());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void enabledThatIsABoxedBoolean_isCheckedForNull() throws Exception {
        var lowered = lower("@State Boolean open; final Query<String> found = Query.of((Repo<String> repo) -> repo.one()).enabled(() -> open);");

        assertInstanceOf(NonNull.class, queryOf(lowered).enabled());
    }

    static List<Arguments> rejected = List.of(
            argumentSet("not final", "Query<String> found = Query.of((Repo<String> repo) -> repo.one());", ErrorCode.QUERY_FIELD_MODIFIERS),
            argumentSet("static", "static final Query<String> found = Query.of((Repo<String> repo) -> repo.one());", ErrorCode.QUERY_FIELD_MODIFIERS),
            argumentSet("private", "private final Query<String> found = Query.of((Repo<String> repo) -> repo.one());", ErrorCode.QUERY_FIELD_MODIFIERS),
            argumentSet("state", "@State final Query<String> found = Query.of((Repo<String> repo) -> repo.one());", ErrorCode.QUERY_FIELD_STATE),
            argumentSet("helper method", "final Query<String> found = make(); static Query<String> make() { return null; }", ErrorCode.QUERY_CHAIN),
            argumentSet("null", "final Query<String> found = null;", ErrorCode.QUERY_CHAIN),
            argumentSet("method reference", "final Query<String> found = Query.of(Repo<String>::one);", ErrorCode.QUERY_LAMBDA),
            argumentSet("block", "final Query<String> found = Query.of((Repo<String> repo) -> { return repo.one(); });", ErrorCode.QUERY_LAMBDA),
            argumentSet("lambda that needs no server", "@State String text; final Query<String> found = Query.of((Repo<String> repo) -> text);", ErrorCode.QUERY_LAMBDA),
            argumentSet("prop", "final Query<String> found; T(Query<String> found) { this.found = found; }", ErrorCode.QUERY_AS_VALUE),
            argumentSet("made in the constructor", "final Query<String> found; T() { this.found = Query.of((Repo<String> repo) -> repo.one()); }", ErrorCode.COMPONENT_CONSTRUCTOR_BODY),
            argumentSet("plain field", "String plain; final Query<String> found = Query.of((Repo<String> repo) -> repo.save(plain));", ErrorCode.STMT_RUN_FIELD),
            argumentSet("callback", "Runnable done; T(Runnable done) { this.done = done; } final Query<String> found = Query.of((Repo<String> repo) -> repo.save(done));", ErrorCode.STMT_RUN_CALLBACK),
            argumentSet("method of the component", "String name() { return null; } final Query<String> found = Query.of((Repo<String> repo) -> repo.save(name()));", ErrorCode.STMT_RUN_INSTANCE_METHOD),
            argumentSet("assignment as the whole body", "@State String text; final Query<String> found = Query.of((Repo<String> repo) -> text = repo.one());", ErrorCode.STMT_RUN_OUTER_ASSIGNMENT),
            argumentSet("compound assignment as the whole body", "@State String text; final Query<String> found = Query.of((Repo<String> repo) -> text += repo.one());", ErrorCode.STMT_RUN_OUTER_ASSIGNMENT),
            argumentSet("debounce two times", "final Query<String> found = Query.of((Repo<String> repo) -> repo.one()).debounce(\"1s\").debounce(\"2s\");", ErrorCode.QUERY_CHAIN),
            argumentSet("settings of a helper", "final Query<String> found = make().debounce(\"1s\"); static Query<String> make() { return null; }", ErrorCode.QUERY_CHAIN),
            argumentSet("debounce without a unit", "final Query<String> found = Query.of((Repo<String> repo) -> repo.one()).debounce(\"300\");", ErrorCode.QUERY_DEBOUNCE),
            argumentSet("debounce that is too long", "final Query<String> found = Query.of((Repo<String> repo) -> repo.one()).debounce(\"1000000s\");", ErrorCode.QUERY_DEBOUNCE),
            argumentSet("debounce from state", "@State String pause; final Query<String> found = Query.of((Repo<String> repo) -> repo.one()).debounce(pause);", ErrorCode.QUERY_DEBOUNCE),
            argumentSet("null debounce", "final Query<String> found = Query.of((Repo<String> repo) -> repo.one()).debounce(null);", ErrorCode.QUERY_DEBOUNCE),
            argumentSet("enabled with a block", "final Query<String> found = Query.of((Repo<String> repo) -> repo.one()).enabled(() -> { return true; });", ErrorCode.QUERY_LAMBDA),
            argumentSet("enabled with a method reference", "boolean open() { return true; } final Query<String> found = Query.of((Repo<String> repo) -> repo.one()).enabled(this::open);", ErrorCode.QUERY_LAMBDA),
            argumentSet("enabled that changes state", "@State boolean open; final Query<String> found = Query.of((Repo<String> repo) -> repo.one()).enabled(() -> open = true);", ErrorCode.VALUE_WRITE_OUTSIDE_HANDLER),
            argumentSet("change of a list", "@State ReactiveList<String> tasks; final Query<Boolean> found = Query.of((Repo<String> repo) -> tasks.add(repo.one()));", ErrorCode.STMT_RUN_BROWSER_CHANGE)
    );

    @ParameterizedTest
    @FieldSource("rejected")
    void declarationThatIsNotAQuery_isReportedOnce(String members, ErrorCode code) throws Exception {
        when(diagnostics.error(any(), any(), any(Object[].class))).thenReturn(Expression.ERROR);

        var lowered = lower(members);

        assertEquals(List.of(), LoweredUnits.componentOf(lowered).queries());
        verify(diagnostics).error(any(), eq(code), any(Object[].class));
        verify(diagnostics, times(1)).error(any(), any(), any(Object[].class));
    }

    @Test
    void queryOfAStaticComponent_andOfAHeadComponent_isReported() throws Exception {
        var query = "final Query<String> found = Query.of((Repo<String> repo) -> repo.one());";

        assertEquals(List.of(), LoweredUnits.componentOf(lower("StaticComponent", "StaticView", "return StaticElements.div();", query)).queries());
        lower("HeadComponent", "HeadView", "return HeadElements.headOf();", query);

        verify(diagnostics, times(2)).error(any(), eq(ErrorCode.QUERY_STATIC_COMPONENT), eq("app.T"), eq("found"));
    }

    static List<Arguments> readAsAValue = List.of(
            argumentSet("local variable", "var copy = found; return ReactiveElements.div();"),
            argumentSet("argument of a component", "return ReactiveElements.div(new Child(found));"),
            argumentSet("argument with this", "return ReactiveElements.div(new Child(this.found));"),
            argumentSet("local variable of a handler", "return ReactiveElements.div(it -> it.onClick(() -> { var copy = found; }));")
    );

    @ParameterizedTest
    @FieldSource("readAsAValue")
    void queryThatIsReadAsAValue_isReportedOnce(String render) throws Exception {
        when(diagnostics.error(any(), any(), any(Object[].class))).thenReturn(Expression.ERROR);

        lower("""
                final Query<String> found = Query.of((Repo<String> repo) -> repo.one());
                """, render);

        verify(diagnostics).error(any(), eq(ErrorCode.QUERY_AS_VALUE), any(Object[].class));
        verify(diagnostics, times(1)).error(any(), any(), any(Object[].class));
    }

    @Test
    void dataOfAQueryAbove_isAnInputWithTheNameOfItsField_andCanBeInTheCondition() throws Exception {
        var lowered = lower("""
                final Query<Integer> total = Query.of((Repo<String> repo) -> repo.all().size());
                final Query<String> found = Query.of((Repo<String> repo) -> repo.save(this.total.data())).enabled(() -> total.data() != null);
                """);

        var query = LoweredUnits.componentOf(lowered).queries().getLast();
        assertEquals(List.of("total"), query.arguments().stream().map(RunArgument::key).toList());
        assertEquals("total", assertInstanceOf(QueryData.class, query.arguments().getFirst().value()).query());
        assertEquals(List.of(new ActionVariable("total", TypeRef.declared("java.lang", "Integer"))), lowered.actions().getLast().arguments());
        assertEquals(Set.of("query:total#data"), query.enabled().reactiveRefs());
        verifyNoInteractions(diagnostics);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "final Query<String> found = Query.of((Repo<String> repo) -> repo.save(this.last.data())); final Query<String> last = Query.of((Repo<String> repo) -> repo.one());",
            "final Query<String> found = Query.of((Repo<String> repo) -> repo.one()).enabled(() -> this.last.data() == null); final Query<String> last = Query.of((Repo<String> repo) -> repo.one());",
            "final Query<String> found = Query.of((Repo<String> repo) -> repo.one()).enabled(() -> this.found.data() == null);"
    })
    void queryThatReadsAQueryThatIsNotAboveIt_isReportedOnce(String members) throws Exception {
        lower(members);

        verify(diagnostics).error(any(), eq(ErrorCode.QUERY_ORDER), eq("found"), any());
        verify(diagnostics, times(1)).error(any(), any(), any(Object[].class));
    }

    @Test
    void queryThatIsAnInputOfAnotherQuery_isReportedAsAValue() throws Exception {
        when(diagnostics.error(any(), any(), any(Object[].class))).thenReturn(Expression.ERROR);

        lower("""
                final Query<String> found = Query.of((Repo<String> repo) -> repo.one());
                final Query<String> other = Query.of((Repo<String> repo) -> repo.save(found));
                """);

        verify(diagnostics, times(1)).error(any(), any(), any(Object[].class));
        verify(diagnostics).error(any(), eq(ErrorCode.QUERY_AS_VALUE), eq("found"));
    }

    private static QueryField queryOf(LoweredUnit lowered) {
        return LoweredUnits.componentOf(lowered).queries().getFirst();
    }

    private LoweredUnit lower(String members) throws Exception {
        return lower(members, "return ReactiveElements.div();");
    }

    private LoweredUnit lower(String members, String render) throws Exception {
        return lower("ReactiveComponent", "ReactiveView", render, members);
    }

    private LoweredUnit lower(String kind, String view, String render, String members) throws Exception {
        var fx = JavacFixture.compile("""
                package app;

                import java.time.Clock;
                import java.util.List;
                import ua.danyazero.obsession.api.*;
                import ua.danyazero.obsession.api.component.*;
                import ua.danyazero.obsession.api.elements.*;
                import ua.danyazero.obsession.api.list.*;
                import ua.danyazero.obsession.api.query.*;
                import ua.danyazero.obsession.api.view.*;

                record Item(long id, String title) { }
                interface Repo<V> {
                    List<V> find(Clock clock, String text, int limit);
                    List<V> all();
                    int count(String text, String filter, long id, String title);
                    String one();
                    String save(Object value);
                }
                class Child implements ReactiveComponent {
                    Child(Query<String> found) { }
                    public ReactiveView render() { return null; }
                }
                class T implements %s {
                    static final int LIMIT = 10;
                    %s
                    public %s render() { %s }
                }
                """.formatted(kind, members, view, render));

        return new Lowerings(fx.javac, diagnostics).components().lower(fx.elements.getTypeElement("app.T"));
    }
}
