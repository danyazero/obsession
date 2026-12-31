package ua.danyazero.obsession.generator.js;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.*;
import ua.danyazero.obsession.blueprint.expression.*;
import ua.danyazero.obsession.blueprint.type.PrimitiveKind;
import ua.danyazero.obsession.blueprint.type.TypeRef;
import ua.danyazero.obsession.generator.Component;
import ua.danyazero.obsession.plan.*;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class JsBundleTest {

    private static final Position AT = Position.NONE;

    private static final Component HOME = new Component(
            "k3f9a",
            component("app.Home", List.of(new StateField("count", new TypeRef.Primitive(PrimitiveKind.INT), null))),
            unit("app.Home", new BoundElement("button", TagKind.NORMAL, new Address(0), List.of(),
                    List.of(event("click", true)), List.of(), null, List.of(),
                    new BinaryExpression(string("n="), BinaryOperator.ADD, variable("count", VariableKind.STATE), AT))));

    private static final Component FIELD = new Component(
            "h77c1",
            component("app.Field", List.of()),
            unit("app.Field", new BoundElement("input", TagKind.VOID, new Address(0),
                    List.of(new Attribute("value", "value", variable("label", VariableKind.REACTIVE_PROP), AttributeKind.VALUE, AT)),
                    List.of(event("input", true), event("click", true), event("focus", false)), List.of(), null, List.of(), null)));

    private static final Component LOGO = new Component(
            "a1b2c",
            component("app.Logo", List.of()),
            unit("app.Logo", new PlainElement("img", TagKind.VOID, List.of(), List.of(), List.of())));

    @Test
    void page_hasTheImports_theDescriptors_theFunctions_theEvents_andTheStart() {
        assertEquals("""
                import {
                  delegateEvents,
                  descriptor,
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
                  u.listen(e0, "click", () => {}, true);
                  u.effect(() => text(e0, "n=" + $count()));
                };

                const U_h77c1 = (u, p, s) => {
                  const e0 = u.el[0];
                  u.listen(e0, "input", () => {}, true);
                  u.listen(e0, "click", () => {}, true);
                  u.listen(e0, "focus", () => {}, false);
                  u.effect(() => property(e0, "value", p.label()));
                };

                delegateEvents(["click", "input"]);
                start(D_k3f9a, U_k3f9a);
                """, JsBundle.print(HOME, List.of(HOME, FIELD), List.of(), RuntimeFixture.MANIFEST));
    }

    @Test
    void componentsAreInTheOrderOfThePlans_andTheStartIsThePage() {
        var bundle = JsBundle.print(HOME, List.of(FIELD, HOME), List.of(), RuntimeFixture.MANIFEST);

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
                """, JsBundle.print(LOGO, List.of(LOGO), List.of(), RuntimeFixture.MANIFEST));
    }

    @Test
    void branchesOfACondition_haveTemplatesAndDescriptors_andABranchWithoutRootHasNone() {
        var open = variable("open", VariableKind.STATE);
        var panel = new Component(
                "p0n31",
                component("app.Panel", List.of(new StateField("open", new TypeRef.Primitive(PrimitiveKind.BOOLEAN), null))),
                unit("app.Panel", new PlainElement("div", TagKind.NORMAL, List.of(), List.of(), List.of(
                        new ShowPlan(new BoundaryId(0), open,
                                new UnitPlan("app.Panel", UnitKind.BRANCH, List.of(new PlainElement("p", TagKind.NORMAL, List.of(), List.of(), List.of(new StaticText(string("yes")))))),
                                new UnitPlan("app.Panel", UnitKind.BRANCH, List.of()))))));

        assertEquals("""
                import {
                  descriptor,
                  signal,
                  start,
                  template
                } from "./runtime.4f2a9c1e.js";

                const D_p0n31 = descriptor(0, "s");
                const T_p0n31_t0 = template("<p>yes</p>");
                const D_p0n31_t0 = descriptor(0, "", T_p0n31_t0);

                const U_p0n31 = (u, p, s) => {
                  const $open = signal(s.open);
                  const U_p0n31_t0 = (u) => {};
                  u.show(0, () => $open(), D_p0n31_t0, U_p0n31_t0, null, null);
                };

                start(D_p0n31, U_p0n31);
                """, JsBundle.print(panel, List.of(panel), List.of(), RuntimeFixture.MANIFEST));
    }

    @Test
    void componentInABranch_hasItsTemplateAndItsInit_andThePageHasNone() {
        var home = new Component(
                "k3f9a",
                component("app.Home", List.of(new StateField("open", new TypeRef.Primitive(PrimitiveKind.BOOLEAN), null))),
                unit("app.Home", new PlainElement("div", TagKind.NORMAL, List.of(), List.of(), List.of(
                        new ShowPlan(new BoundaryId(0), variable("open", VariableKind.STATE),
                                new UnitPlan("app.Home", UnitKind.BRANCH, List.of(new ComponentPlan("app.Counter", new BoundaryId(0), List.of()))),
                                new UnitPlan("app.Home", UnitKind.BRANCH, List.of()))))));
        var counter = new Component(
                "h77c1",
                component("app.Counter", List.of(new StateField("count", new TypeRef.Primitive(PrimitiveKind.INT), new LiteralExpression(1, LiteralKind.INT, AT)))),
                unit("app.Counter", new PlainElement("b", TagKind.NORMAL, List.of(), List.of(), List.of())));

        var bundle = JsBundle.print(home, List.of(home, counter), List.of(), RuntimeFixture.MANIFEST);

        assertTrue(bundle.contains("""
                const D_k3f9a = descriptor(0, "s");
                const T_k3f9a_t0 = fragment("<!--$h77c1 id=0--><!--/-->");
                const D_k3f9a_t0 = descriptor(0, "c", T_k3f9a_t0);
                const T_h77c1 = template("<b></b>");
                const D_h77c1 = descriptor(0, "", T_h77c1, (z) => ({ count: 1, ...z }));
                """), bundle);
    }

    @Test
    void closureThatHasAHashMoreThanOneTime_isRejected() {
        var error = assertThrows(IllegalArgumentException.class, () -> JsBundle.print(HOME,  List.of(HOME, new Component("k3f9a", LOGO.blueprint(), LOGO.plan())), List.of(), RuntimeFixture.MANIFEST));

        assertEquals("The closure has the hash k3f9a more than one time", error.getMessage());
    }

    @Test
    void closureThatHasAComponentMoreThanOneTime_isRejected() {
        var error = assertThrows(IllegalArgumentException.class, () -> JsBundle.print(HOME,  List.of(HOME, new Component("b4d2e", HOME.blueprint(), HOME.plan())), List.of(), RuntimeFixture.MANIFEST));

        assertEquals("The closure has the component app.Home more than one time", error.getMessage());
    }

    private static ComponentBlueprint component(String name, List<StateField> state) {
        var simpleName = name.substring(name.lastIndexOf('.') + 1);
        return new ComponentBlueprint(name, simpleName, simpleName + ".java", !state.isEmpty(), null, null, state, List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(),
                new ElementNode("div", TagKind.NORMAL, List.of(), List.of(), List.of(), null, List.of(), AT));
    }

    private static UnitPlan unit(String owner, PlanNode root) {
        return new UnitPlan(owner, UnitKind.COMPONENT, List.of(root));
    }

    private static EventAttribute event(String name, boolean delegated) {
        return new EventAttribute("on" + name, name, delegated, new HandlerExpression(null, List.of(), new BlockExpression(List.of(), AT), AT), AT);
    }

    private static VariableExpression variable(String name, VariableKind kind) {
        return new VariableExpression(name, kind, AT);
    }

    private static LiteralExpression string(String value) {
        return new LiteralExpression(value, LiteralKind.STRING, AT);
    }
}
