package ua.danyazero.obsession.blueprint.expression;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.JsExport;
import ua.danyazero.obsession.blueprint.LiteralKind;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.VariableKind;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class WidgetTest {

    private static final JsExport LINE = new JsExport("acme/charts.js", "line");
    private static final Expression POINTS = new VariableExpression("points", VariableKind.STATE, Position.NONE);
    private static final Expression COLOR = new VariableExpression("color", VariableKind.STATE, Position.NONE);
    private static final Expression RED = new LiteralExpression("red", LiteralKind.STRING, Position.NONE);

    @Test
    void mount_dependsOnTheValuesOfItsArguments_andNotOnTheBodyOfALambda() {
        var select = new HandlerExpression(null, List.of(), COLOR, Position.NONE);

        assertEquals(Set.of("state:points"), mount(POINTS, RED, select).reactiveRefs());
        assertFalse(mount(RED).isReactive());
    }

    @Test
    void element_dependsOnTheArgumentsOfItsMount() {
        var element = new ElementNode("div", TagKind.NORMAL, List.of(), List.of(), List.of(), mount(POINTS), List.of(new TextNode(COLOR, Position.NONE)), Position.NONE);

        assertEquals(Set.of("state:points", "state:color"), element.reactiveRefs());
    }

    @Test
    void readOfAWidget_isNotReactive_andCanBeNull() {
        var read = new WidgetRead("chart", Position.NONE);

        assertFalse(read.isReactive());
        assertFalse(read.isNeverNull());
    }

    @Test
    void callOfAWidget_dependsOnItsArguments_andItsResultCanBeNull() {
        var call = call(List.of(POINTS, RED));

        assertEquals(Set.of("state:points"), call.reactiveRefs());
        assertFalse(call.isNeverNull());
    }

    @Test
    void arguments_areCopied() {
        var arguments = new ArrayList<>(List.of(POINTS, RED));
        var mount = new WidgetMount(LINE, arguments, "chart", Position.NONE);
        var call = call(arguments);
        arguments.clear();

        assertEquals(List.of(POINTS, RED), mount.arguments());
        assertEquals(List.of(POINTS, RED), call.arguments());
    }

    private static WidgetMount mount(Expression... arguments) {
        return new WidgetMount(LINE, List.of(arguments), null, Position.NONE);
    }

    private static WidgetCall call(List<Expression> arguments) {
        return new WidgetCall(new NonNull(new WidgetRead("chart", Position.NONE)), "imageUri", arguments, Position.NONE);
    }
}
