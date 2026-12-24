package ua.danyazero.obsession.generator.markup;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.AttributeKind;
import ua.danyazero.obsession.blueprint.ListKey;
import ua.danyazero.obsession.blueprint.LiteralKind;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.VariableKind;
import ua.danyazero.obsession.blueprint.expression.*;
import ua.danyazero.obsession.blueprint.expression.Attribute;
import ua.danyazero.obsession.blueprint.type.TypeRef;
import ua.danyazero.obsession.plan.*;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class MarkupBuilderTest {

    @Test
    void plainElements_andTheirText_areOneStatic() {
        var unit = unit(element("div", List.of(), List.of(), element("h1", List.of(), List.of(), text("Tasks")), text("All done")));

        assertEquals(List.of(new Static("<div><h1>Tasks</h1>All done</div>")), build(unit));
    }

    @Test
    void roots_ofAUnit_areMergedIntoOneStatic() {
        var unit = new UnitPlan("app.Home", UnitKind.SLOT, List.of(element("b", List.of(), List.of()), text(" and "), element("i", List.of(), List.of())));

        assertEquals(List.of(new Static("<b></b> and <i></i>")), build(unit));
    }

    @Test
    void text_isEscaped_whenTheProgramIsBuilt() {
        assertEquals(List.of(new Static("<p>a &amp; &lt;b> \"c\"</p>")), build(unit(element("p", List.of(), List.of(), text("a & <b> \"c\"")))));
    }

    @Test
    void textThatIsNullOrEmpty_writesNothing() {
        var unit = unit(element("p", List.of(), List.of(), new StaticText(literal(null, LiteralKind.NULL)), text("")));

        assertEquals(List.of(new Static("<p></p>")), build(unit));
    }

    @Test
    void numberAndEnumConstant_areWrittenAsJavaWritesThem() {
        var unit = unit(element("p", List.of(), List.of(),
                new StaticText(literal(42, LiteralKind.INT)), new StaticText(literal(0.5, LiteralKind.DOUBLE))));
        var withEnum = unit(element("p", List.of(attribute("data-state", new EnumConstantExpression("app.State", "OPEN", Position.NONE), AttributeKind.VALUE)), List.of()));

        assertEquals(List.of(new Static("<p>420.5</p>")), build(unit));
        assertEquals(List.of(new Static("<p data-state=\"OPEN\"></p>")), build(withEnum));
    }

    @Test
    void attributes_keepTheOrderOfThePlan_andAreEscaped() {
        var unit = unit(element("a", List.of(
                attribute("href", string("/a?x=1&y=\"2\""), AttributeKind.VALUE),
                attribute("title", string("it's <b>"), AttributeKind.VALUE)), List.of()));

        assertEquals(List.of(new Static("<a href=\"/a?x=1&amp;y=&quot;2&quot;\" title=\"it's &lt;b>\"></a>")), build(unit));
    }

    @Test
    void constantUrlAttribute_withAnUnsafeScheme_isWrittenAsAboutInvalid() {
        var unit = unit(element("a", List.of(
                attribute("href", string("javascript:alert(1)"), AttributeKind.URL)), List.of()));

        assertEquals(List.of(new Static("<a href=\"about:invalid\"></a>")), build(unit));
    }

    @Test
    void attributeWithoutAValue_isNotWritten() {
        var unit = unit(element("div", List.of(
                attribute("title", literal(null, LiteralKind.NULL), AttributeKind.VALUE),
                attribute("class", string(""), AttributeKind.CLASS),
                attribute("hidden", literal(false, LiteralKind.BOOLEAN), AttributeKind.BOOLEAN)), List.of()));

        assertEquals(List.of(new Static("<div></div>")), build(unit));
    }

    @Test
    void trueBooleanAttribute_isOnlyItsName_andClassIsAValue() {
        var unit = unit(element("input", TagKind.VOID, List.of(
                attribute("disabled", literal(true, LiteralKind.BOOLEAN), AttributeKind.BOOLEAN),
                attribute("class", string("big"), AttributeKind.CLASS)), List.of()));

        assertEquals(List.of(new Static("<input disabled class=\"big\">")), build(unit));
    }

    @Test
    void styleVariables_areOneStyleAttribute_afterTheOtherAttributes() {
        var unit = unit(element("div", List.of(attribute("id", string("x"), AttributeKind.VALUE)), List.of(
                new StyleVariable("--w", string("10px")),
                new StyleVariable("--skip", literal(null, LiteralKind.NULL)),
                new StyleVariable("--bg", string("url(\"a.png\")")))));

        assertEquals(List.of(new Static("<div id=\"x\" style=\"--w:10px;--bg:url(&quot;a.png&quot;);\"></div>")), build(unit));
    }

    @Test
    void styleThatLeavesTheDeclaration_isRejected() {
        var unit = unit(element("div", List.of(), List.of(new StyleVariable("--w", string("1px; color: red")))));

        assertThrows(IllegalArgumentException.class, () -> MarkupBuilder.build(unit));
    }

    @Test
    void voidElement_hasNoClosingTag() {
        assertEquals(List.of(new Static("<p><br>a</p>")),
                build(unit(element("p", List.of(), List.of(), element("br", TagKind.VOID, List.of(), List.of()), text("a")))));
    }

    @Test
    void emptyBranch_hasNoOperations() {
        assertEquals(List.of(), build(new UnitPlan("app.Home", UnitKind.BRANCH, List.of())));
    }

    @Test
    void nodeThatTheProgramDoesNotSupportYet_isRejected() {
        var unit = unit(element("p", List.of(), List.of(), new RowComponent("app.Row", List.of())));

        assertThrows(IllegalArgumentException.class, () -> MarkupBuilder.build(unit));
    }

    @Test
    void dynamicText_isATextOperation_betweenTheCommentsOfItsBoundary() {
        var count = new VariableExpression("count", VariableKind.STATE, Position.NONE);
        var unit = unit(element("p", List.of(), List.of(), text("a"), new BoundaryText(new BoundaryId(3), count), text("b")));

        assertEquals(List.of(new Static("<p>a<!--$ id=3-->"), new Text(count), new Static("<!--/-->b</p>")), build(unit));
    }

    @Test
    void childComponent_isAnOperation_betweenTheStaticsOfItsParent() {
        var child = new ComponentPlan("app.Counter", new BoundaryId(0), List.of(
                new ViewArgument(TypeRef.declared("app", "View"), List.of())));
        var unit = unit(element("div", List.of(), List.of(), text("a"), child, text("b")));

        assertEquals(List.of(new Static("<div>a"), new Push("</div>"), new Child(child), Pop.POP, new Static("b</div>")), build(unit));
    }

    @Test
    void childComponentWithTheContentOfASlot_isAChildOperation_thatCarriesTheContent() {
        var content = new TextContent("body", new BoundaryId(1), string("x"));
        var child = new ComponentPlan("app.Panel", new BoundaryId(0), List.of(new ViewArgument(TypeRef.declared("app", "View"), List.of(content))));

        assertEquals(List.of(new Static("<div>"), new Push("</div>"), new Child(child), Pop.POP, new Static("</div>")), build(unit(element("div", List.of(), List.of(), child))));
    }

    @Test
    void condition_isAShowBetweenThePairOfItsBoundary_andWithoutABoundaryInItsBranchesHasNoPush() {
        var show = new ShowPlan(new BoundaryId(0), new VariableExpression("open", VariableKind.STATE, Position.NONE),
                new UnitPlan("app.Home", UnitKind.BRANCH, List.of(element("p", List.of(), List.of(), text("yes")))),
                new UnitPlan("app.Home", UnitKind.BRANCH, List.of()));

        assertEquals(List.of(new Static("<div><!--$ id=0-->"), new Show(show), new Static("<!--/--></div>")),
                build(unit(element("div", List.of(), List.of(), show))));
    }

    @Test
    void list_isAnEachBetweenThePairOfItsBoundary() {
        var row = new UnitPlan("app.Home", UnitKind.ITEM, List.of(element("li", List.of(), List.of())));
        var list = new ListPlan(new BoundaryId(2), new VariableExpression("tasks", VariableKind.STATE, Position.NONE),
                "task", TypeRef.declared("app", "Task"), new ListKey.Field("id"), java.util.Set.of(), row);

        assertEquals(List.of(new Static("<ul><!--$ id=2-->"), new Push("<!--/--></ul>"), new Each(list), Pop.POP, new Static("<!--/--></ul>")),
                build(unit(element("ul", List.of(), List.of(), list))));
    }

    @Test
    void slot_isASlotOperation_inPlaceOfTheContent() {
        var body = new SlotPlan("body", 0);
        var unit = unit(element("p", List.of(), List.of(), text("a"), body));

        assertEquals(List.of(new Static("<p>a"), new Push("</p>"), new Slot(body), Pop.POP, new Static("</p>")), build(unit));
    }

    @Test
    void pushBeforeAChild_hasTheClosingTagsOfTheOpenElements_innermostFirst() {
        var child = new ComponentPlan("app.Counter", new BoundaryId(0), List.of());
        var unit = unit(element("main", List.of(), List.of(),
                element("h1", List.of(), List.of(), text("Tasks")),
                element("section", List.of(), List.of(), child)));

        assertEquals(List.of(new Static("<main><h1>Tasks</h1><section>"), new Push("</section></main>"), new Child(child), Pop.POP, new Static("</section></main>")),
                build(unit));
    }

    @Test
    void childWithoutAnOpenElement_hasNoPush() {
        var child = new ComponentPlan("app.Counter", new BoundaryId(0), List.of());
        var unit = new UnitPlan("app.Home", UnitKind.SLOT, List.of(element("br", TagKind.VOID, List.of(), List.of()), child));

        assertEquals(List.of(new Static("<br>"), new Child(child)), build(unit));
    }

    @Test
    void pushBeforeAList_startsWithTheEndOfItsBoundary_alsoWhenNoElementIsOpen() {
        var row = new UnitPlan("app.Home", UnitKind.ITEM, List.of(element("li", List.of(), List.of())));
        var list = new ListPlan(new BoundaryId(0), new VariableExpression("tasks", VariableKind.STATE, Position.NONE),
                "task", TypeRef.declared("app", "Task"), new ListKey.Field("id"), java.util.Set.of(), row);

        assertEquals(List.of(new Static("<!--$ id=0-->"), new Push("<!--/-->"), new Each(list), Pop.POP, new Static("<!--/-->")),
                build(new UnitPlan("app.Home", UnitKind.COMPONENT, List.of(list))));
    }

    @Test
    void pushBeforeACondition_startsWithTheEndOfItsBoundary_whenABranchOpensABoundary() {
        var badge = new ComponentPlan("app.Badge", new BoundaryId(0), List.of());
        var show = new ShowPlan(new BoundaryId(1), new VariableExpression("open", VariableKind.STATE, Position.NONE),
                new UnitPlan("app.Home", UnitKind.BRANCH, List.of()),
                new UnitPlan("app.Home", UnitKind.BRANCH, List.of(element("p", List.of(), List.of(), badge))));

        assertEquals(List.of(new Static("<div><!--$ id=1-->"), new Push("<!--/--></div>"), new Show(show), Pop.POP, new Static("<!--/--></div>")),
                build(unit(element("div", List.of(), List.of(), show))));
    }

    @Test
    void pushBeforeACondition_seesABoundaryInANestedCondition() {
        var inner = new ShowPlan(new BoundaryId(0), new VariableExpression("more", VariableKind.STATE, Position.NONE),
                new UnitPlan("app.Home", UnitKind.BRANCH, List.of(new SlotPlan("body", 0))),
                new UnitPlan("app.Home", UnitKind.BRANCH, List.of()));
        var show = new ShowPlan(new BoundaryId(1), new VariableExpression("open", VariableKind.STATE, Position.NONE),
                new UnitPlan("app.Home", UnitKind.BRANCH, List.of(element("p", List.of(), List.of(), inner))),
                new UnitPlan("app.Home", UnitKind.BRANCH, List.of()));

        assertEquals(List.of(new Static("<!--$ id=1-->"), new Push("<!--/-->"), new Show(show), Pop.POP, new Static("<!--/-->")),
                build(new UnitPlan("app.Home", UnitKind.COMPONENT, List.of(show))));
    }

    @Test
    void everyPush_isFollowedByOneOperationThatOpensABoundary_andThenByAPop() {
        var badge = new ComponentPlan("app.Badge", new BoundaryId(0), List.of());
        var row = new UnitPlan("app.Home", UnitKind.ITEM, List.of(element("li", List.of(), List.of())));
        var list = new ListPlan(new BoundaryId(1), new VariableExpression("tasks", VariableKind.STATE, Position.NONE),
                "task", TypeRef.declared("app", "Task"), new ListKey.Field("id"), java.util.Set.of(), row);
        var unit = unit(element("main", List.of(), List.of(),
                element("p", List.of(), List.of(), text("a"), badge, text("b")),
                element("ul", List.of(), List.of(), list),
                new SlotPlan("body", 2)));

        var ops = build(unit);

        var pushes = 0;
        for (var i = 0; i < ops.size(); i++) {
            if (ops.get(i) instanceof Push) {
                pushes++;
                var next = ops.get(i + 1);
                assertTrue(next instanceof Child || next instanceof Each || next instanceof Show || next instanceof Slot, ops.toString());
                assertEquals(Pop.POP, ops.get(i + 2), ops.toString());
            }
        }
        assertEquals(3, pushes, ops.toString());
        assertEquals(3, ops.stream().filter(Pop.class::isInstance).count(), ops.toString());
    }

    @Test
    void emptyPush_isRejected() {
        assertThrows(IllegalArgumentException.class, () -> new Push(""));
    }

    private static List<Op> build(UnitPlan unit) {
        return MarkupBuilder.build(unit).ops();
    }

    private static UnitPlan unit(PlanNode root) {
        return new UnitPlan("app.Home", UnitKind.COMPONENT, List.of(root));
    }

    private static PlainElement element(String tag, List<Attribute> attributes, List<StyleVariable> styles, PlanNode... children) {
        return element(tag, TagKind.NORMAL, attributes, styles, children);
    }

    private static PlainElement element(String tag, TagKind kind, List<Attribute> attributes, List<StyleVariable> styles, PlanNode... children) {
        return new PlainElement(tag, kind, attributes, styles, List.of(children));
    }

    private static Attribute attribute(String name, Expression value, AttributeKind kind) {
        return new Attribute(name, name, value, kind, Position.NONE);
    }

    private static StaticText text(String value) {
        return new StaticText(string(value));
    }

    private static LiteralExpression string(String value) {
        return literal(value, LiteralKind.STRING);
    }

    private static LiteralExpression literal(Object value, LiteralKind kind) {
        return new LiteralExpression(value, kind, Position.NONE);
    }
}
