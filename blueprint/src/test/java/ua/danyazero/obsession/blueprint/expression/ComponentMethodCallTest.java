package ua.danyazero.obsession.blueprint.expression;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.FunctionBody;
import ua.danyazero.obsession.blueprint.LiteralKind;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.VariableKind;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ComponentMethodCallTest {

    private static final Position AT = Position.NONE;

    @Test
    void reactiveRefs_areTheReadsOfEachStatementOfTheMethod_andOfTheArguments() {
        var body = new BlockExpression(List.of(
                new LocalDeclaration(new VariableExpression("text", VariableKind.LOCAL, AT), state("title"), AT),
                new IfStatement(state("open"),
                        new ReturnStatement(state("whenOpen"), AT),
                        new BlockExpression(List.of(new ReturnStatement(state("whenClosed"), AT)), AT), AT),
                new IfStatement(new LiteralExpression(true, LiteralKind.BOOLEAN, AT), new ReturnStatement(AT), null, AT)
        ), AT);
        var call = new ComponentMethodCall("label", new FunctionBody(List.of(), body, AT), List.of(state("argument")), AT);

        assertEquals(Set.of("state:title", "state:open", "state:whenOpen", "state:whenClosed", "state:argument"), call.reactiveRefs());
    }

    private static VariableExpression state(String name) {
        return new VariableExpression(name, VariableKind.STATE, AT);
    }
}
