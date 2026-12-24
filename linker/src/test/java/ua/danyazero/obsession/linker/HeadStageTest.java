package ua.danyazero.obsession.linker;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.diagnostics.Frame;
import ua.danyazero.obsession.blueprint.diagnostics.Problem;
import ua.danyazero.obsession.blueprint.expression.ConditionExpression;
import ua.danyazero.obsession.blueprint.expression.ElementNode;
import ua.danyazero.obsession.blueprint.expression.HeadNode;
import ua.danyazero.obsession.blueprint.expression.TextNode;

import java.util.List;
import ua.danyazero.obsession.blueprint.Argument;
import ua.danyazero.obsession.blueprint.HeadBlueprint;
import ua.danyazero.obsession.blueprint.HeadUnit;
import ua.danyazero.obsession.blueprint.LiteralKind;
import ua.danyazero.obsession.blueprint.LocalBinding;
import ua.danyazero.obsession.blueprint.PropField;
import ua.danyazero.obsession.blueprint.Target;
import ua.danyazero.obsession.blueprint.expression.LetExpression;
import ua.danyazero.obsession.blueprint.expression.LiteralExpression;
import ua.danyazero.obsession.blueprint.expression.VariableExpression;
import ua.danyazero.obsession.blueprint.type.TypeRef;

import static org.junit.jupiter.api.Assertions.*;
import static ua.danyazero.obsession.linker.Blueprints.*;

public class HeadStageTest {

    @Test
    void titleOfThePage_andATitleInHead_areReported() {
        var result = Linker.link("app.Product", source(
                page("app.Product", "Shop", headOf(title("Product", 12)))));

        var problem = result.problems().getFirst();
        assertEquals(List.of(ErrorCode.PAGE_TITLE_DUPLICATE), codes(result));
        assertEquals(List.of("app.Product", "2"), problem.args());
        assertEquals(List.of(new Frame("app.Product", "Product.java", at(12))), problem.trail());
    }

    @Test
    void titleInHead_andATitleInAHeadComponent_areReported() {
        var result = Linker.link("app.Product", source(
                page("app.Product", "", headOf(title("Product", 12), ref("app.Seo", 13))),
                headComponent("app.Seo", ref("app.Titled", 4)),
                headComponent("app.Titled", title("Seo", 7))));

        var problem = result.problems().getFirst();
        assertEquals(List.of(ErrorCode.PAGE_TITLE_DUPLICATE), codes(result));
        assertEquals(List.of(
                new Frame("app.Product", "Product.java", at(12)),
                new Frame("app.Titled", "Titled.java", at(7))), problem.trail());
    }

    @Test
    void headComponentWithATitle_usedTwice_isReported() {
        var result = Linker.link("app.Product", source(
                page("app.Product", "", headOf(ref("app.Titled", 12), ref("app.Titled", 13))),
                headComponent("app.Titled", title("Seo", 7))));

        assertEquals(List.of(ErrorCode.PAGE_TITLE_DUPLICATE), codes(result));
    }

    @Test
    void oneTitle_isAccepted() {
        assertFalse(Linker.link("app.Product", source(
                page("app.Product", "Shop", headOf(ref("app.Seo", 12))),
                headComponent("app.Seo"))).hasErrors());
        assertFalse(Linker.link("app.Product", source(
                page("app.Product", "", headOf(ref("app.Titled", 12))),
                headComponent("app.Titled", title("Seo", 7)))).hasErrors());
    }

    @Test
    void titleInEachBranchOfACondition_isOneTitle() {
        var result = Linker.link("app.Product", source(
                page("app.Product", "", headOf(new ConditionExpression(
                        lit("x"), title("One", 12), title("Other", 13), at(12))))));

        assertFalse(result.hasErrors(), result.problems().toString());
    }

    @Test
    void headComponentThatIsMissing_isReported() {
        var result = Linker.link("app.Product", source(
                page("app.Product", "", headOf(ref("app.Seo", 12)))));

        assertEquals(List.of(ErrorCode.LINK_UNIT_MISSING), codes(result));
    }

    @Test
    void headComponentThatContainsItself_isACycle() {
        var result = Linker.link("app.Product", source(
                page("app.Product", "", headOf(ref("app.Seo", 12))),
                headComponent("app.Seo", title("Seo", 3), ref("app.Seo", 4))));

        assertEquals(List.of(ErrorCode.LINK_COMPONENT_CYCLE), codes(result));
    }

    @Test
    void headComponent_isPutIntoTheHeadOfThePage_withTheValuesOfItsProps() {
        var result = Linker.link("app.Product", source(
                page("app.Product", "", headOf(ref("app.Seo", 12, arg("title", lit("Lamp"))))),
                headComponent("app.Seo", title("Seo", 3))));

        assertFalse(result.hasErrors(), result.problems().toString());
        var head = assertInstanceOf(HeadNode.class, result.head());
        var seo = assertInstanceOf(HeadNode.class, head.children().getFirst());
        assertEquals("title", assertInstanceOf(ElementNode.class, seo.children().getFirst()).tag());
    }

    @Test
    void propOfAHeadComponent_getsTheValueOfThePage() {
        var result = Linker.link("app.Product", source(
                page("app.Product", "", headOf(ref("app.Titled", 12, arg("title", lit("Lamp"))))),
                headComponent("app.Titled", text(prop("title")))));

        var head = assertInstanceOf(HeadNode.class, result.head());
        var titled = assertInstanceOf(HeadNode.class, head.children().getFirst());
        assertEquals(lit("Lamp"), assertInstanceOf(TextNode.class, titled.children().getFirst()).value());
        assertFalse(result.views().containsKey("app.Titled"));
        assertFalse(result.ids().containsKey("app.Titled"));
    }

    @Test
    void nullPropOfAHeadComponent_isDeclaredWithTheTypeOfTheField() {
        var string = TypeRef.declared("java.lang", "String");
        var nothing = new LiteralExpression(null, LiteralKind.NULL, at(12));
        var argument = new Argument(string, new TypeRef.Null(), nothing, List.of(new Target.Prop("title")));
        var titled = new HeadUnit(new HeadBlueprint("app.Titled", "Titled", "Titled.java",
                List.of(new PropField("title", string, false, null)), List.of(), headOf(text(prop("title")))));

        var result = Linker.link("app.Product", source(page("app.Product", "", headOf(ref("app.Titled", 12, argument))), titled));

        assertEquals(List.of(), codes(result));
        var let = assertInstanceOf(LetExpression.class, assertInstanceOf(HeadNode.class, result.head()).children().getFirst());
        assertEquals(List.of(new LocalBinding("title", string, new TypeRef.Null(), nothing, at(12))), let.bindings());
        var read = assertInstanceOf(TextNode.class, assertInstanceOf(HeadNode.class, let.body()).children().getFirst()).value();
        assertEquals("title", assertInstanceOf(VariableExpression.class, read).name());
    }

    @Test
    void pageWithoutHead_hasNoHead() {
        assertNull(Linker.link("app.Home", source(component("app.Home"))).head());
    }

    @Test
    void nodeThatIsNotOfTheHead_isReported() {
        var result = Linker.link("app.Product", source(
                page("app.Product", "", headOf(slot("body")))));

        assertEquals(List.of(ErrorCode.LINK_PLAN_UNSUPPORTED), codes(result));
        assertEquals(List.of("app.Product", "SlotExpression"), result.problems().getFirst().args());
    }

    private static List<ErrorCode> codes(LinkResult result) {
        return result.problems().stream().map(Problem::code).toList();
    }
}
