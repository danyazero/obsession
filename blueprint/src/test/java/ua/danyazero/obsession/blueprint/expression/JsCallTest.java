package ua.danyazero.obsession.blueprint.expression;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.FieldSource;
import ua.danyazero.obsession.blueprint.JsExport;
import ua.danyazero.obsession.blueprint.LiteralKind;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.VariableKind;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

class JsCallTest {

    private static final JsExport VALID = new JsExport("acme-forms/validators.js", "valid");
    private static final Expression RULE = new SharedConstant("app.SignUp", "EMAIL", Position.NONE);
    private static final Expression EMAIL = new VariableExpression("email", VariableKind.STATE, Position.NONE);
    private static final Expression LIMIT = new VariableExpression("limit", VariableKind.STATE, Position.NONE);

    static List<Arguments> calls = List.of(
            argumentSet("client", (Function<List<Expression>, JsCall>) it -> new ClientCall(VALID, it, Position.NONE)),
            argumentSet("isomorphic", (Function<List<Expression>, JsCall>) it -> new IsomorphicCall(VALID, "app.Forms", "valid", it, Position.NONE))
    );

    @ParameterizedTest
    @FieldSource("calls")
    void call_dependsOnTheValuesOfAllItsArguments(Function<List<Expression>, JsCall> call) {
        assertEquals(Set.of("state:email", "state:limit"), call.apply(List.of(RULE, EMAIL, LIMIT)).reactiveRefs());
        assertFalse(call.apply(List.of(RULE, new LiteralExpression("a", LiteralKind.STRING, Position.NONE))).isReactive());
    }

    @ParameterizedTest
    @FieldSource("calls")
    void result_canBeNull(Function<List<Expression>, JsCall> call) {
        assertFalse(call.apply(List.of(EMAIL)).isNeverNull());
    }

    @ParameterizedTest
    @FieldSource("calls")
    void call_keepsACopyOfItsArguments(Function<List<Expression>, JsCall> make) {
        var arguments = new ArrayList<>(List.of(RULE, EMAIL));
        var call = make.apply(arguments);
        arguments.clear();

        assertEquals(List.of(RULE, EMAIL), call.arguments());
    }
}
