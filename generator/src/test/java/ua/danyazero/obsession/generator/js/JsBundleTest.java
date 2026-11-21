package ua.danyazero.obsession.generator.js;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.FieldSource;
import ua.danyazero.obsession.blueprint.*;
import ua.danyazero.obsession.blueprint.expression.*;
import ua.danyazero.obsession.plan.*;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

public class JsBundleTest {

    private static final Position AT = Position.NONE;

    private static final JsBundle.Component HOME = new JsBundle.Component(
            component("app.Home", List.of(new StateField("count", "int", null))),
            "k3f9a",
            unit("app.Home", new BoundElement("button", TagKind.NORMAL, new Address(0), List.of(),
                    List.of(event("click", true)), List.of(), List.of(),
                    new BinaryExpression(string("n="), BinaryOperator.ADD, variable("count", VariableKind.STATE), AT))));

    private static final JsBundle.Component FIELD = new JsBundle.Component(
            component("app.Field", List.of()),
            "h77c1",
            unit("app.Field", new BoundElement("input", TagKind.VOID, new Address(0),
                    List.of(new Attribute("value", "value", variable("label", VariableKind.REACTIVE_PROP), AttributeKind.VALUE, AT)),
                    List.of(event("input", true), event("click", true), event("focus", false)), List.of(), List.of(), null)));

    private static final JsBundle.Component LOGO = new JsBundle.Component(
            component("app.Logo", List.of()),
            "a1b2c",
            unit("app.Logo", new PlainElement("img", TagKind.VOID, List.of(), List.of(), List.of())));

    @Test
    void page_hasTheImports_theDescriptors_theFunctions_theEvents_andTheStart() {
        assertEquals("""
                import {
                  delegateEvents,
                  descriptor,
                  effect,
                  listen,
                  property,
                  signal,
                  start,
                  text
                } from "./runtime.4f2a9c1e.js";

                const D_k3f9a = descriptor(1, "");
                const D_h77c1 = descriptor(1, "");

                const U_k3f9a = (u, p, s) => {
                  const $count = signal(s.count);
                  const e0 = u.el[0];
                  listen(e0, "click", () => {}, true);
                  effect(() => text(e0, "n=" + $count()));
                };

                const U_h77c1 = (u, p, s) => {
                  const e0 = u.el[0];
                  listen(e0, "input", () => {}, true);
                  listen(e0, "click", () => {}, true);
                  listen(e0, "focus", () => {}, false);
                  effect(() => property(e0, "value", p.label()));
                };

                delegateEvents(["click", "input"]);
                start(D_k3f9a, U_k3f9a);
                """, JsBundle.print(RuntimeFixture.MANIFEST, "app.Home", List.of(HOME, FIELD)));
    }

    @Test
    void componentsAreInTheOrderOfThePlans_andTheStartIsThePage() {
        var bundle = JsBundle.print(RuntimeFixture.MANIFEST, "app.Home", List.of(FIELD, HOME));

        assertTrue(bundle.indexOf("const U_h77c1") < bundle.indexOf("const U_k3f9a"));
        assertTrue(bundle.endsWith("start(D_k3f9a, U_k3f9a);\n"));
    }

    @Test
    void pageWithoutDelegatedEvents_doesNotDelegateEvents() {
        assertEquals("""
                import {
                  descriptor,
                  start
                } from "./runtime.4f2a9c1e.js";

                const D_a1b2c = descriptor(0, "");

                const U_a1b2c = (u, p, s) => {};

                start(D_a1b2c, U_a1b2c);
                """, JsBundle.print(RuntimeFixture.MANIFEST, "app.Logo", List.of(LOGO)));
    }

    static List<Arguments> rejectArguments = List.of(
            argumentSet("page without a plan", "app.Home", List.of(LOGO)),
            argumentSet("hash two times", "app.Home", List.of(HOME, new JsBundle.Component(LOGO.blueprint(), "k3f9a", LOGO.plan())))
    );

    @ParameterizedTest
    @FieldSource("rejectArguments")
    void closureThatTheBundleCannotStart_isRejected(String root, List<JsBundle.Component> components) {
        assertThrows(IllegalArgumentException.class, () -> JsBundle.print(RuntimeFixture.MANIFEST, root, components));
    }

    private static ComponentBlueprint component(String name, List<StateField> state) {
        var simpleName = name.substring(name.lastIndexOf('.') + 1);
        return new ComponentBlueprint(name, simpleName, simpleName + ".java", !state.isEmpty(), null, state, List.of(), List.of(), List.of(), null);
    }

    private static UnitPlan unit(String owner, PlanNode root) {
        return new UnitPlan(owner, UnitKind.COMPONENT, List.of(root));
    }

    private static EventAttribute event(String name, boolean delegated) {
        return new EventAttribute("on" + name, name, delegated, new HandlerExpression(List.of(), new BlockExpression(List.of(), AT), AT), AT);
    }

    private static VariableExpression variable(String name, VariableKind kind) {
        return new VariableExpression(name, kind, AT);
    }

    private static LiteralExpression string(String value) {
        return new LiteralExpression(value, LiteralKind.STRING, AT);
    }
}
