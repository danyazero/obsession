package ua.danyazero.obsession.processor;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.Target;
import ua.danyazero.obsession.blueprint.VariableKind;
import ua.danyazero.obsession.blueprint.expression.*;
import ua.danyazero.obsession.plan.*;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class SlotsTest {

    private static final String HEADER = """
            import static ua.danyazero.obsession.api.elements.ReactiveElements.div;
            import ua.danyazero.obsession.api.State;
            import ua.danyazero.obsession.api.Text;
            import ua.danyazero.obsession.api.component.*;
            import ua.danyazero.obsession.api.view.*;
            """;

    private static final String PANEL = """
            class Panel implements ReactiveComponent {
                ReactiveChild body;
                Panel(ReactiveChild body) { this.body = body; }
                public ReactiveView render() { return div(Text.of("title"), body); }
            }
            """;

    private static final String STATEFUL_PANEL = """
            class Panel implements ReactiveComponent {
                @State int opened;
                ReactiveChild body;
                Panel(ReactiveChild body) { this.body = body; }
                public ReactiveView render() { return div(a -> a.onClick(() -> opened++), body); }
            }
            """;

    private static final String HOME = """
            @ua.danyazero.obsession.api.Page(path = "/")
            class Home implements ReactiveComponent {
                @State int count;
                public ReactiveView render() {
                    return div(new Panel(div(a -> a.onClick(() -> count++), Text.of(count))));
                }
            }
            """;

    private final ObsessionProcessor processor = new ObsessionProcessor();

    @Test
    void wrapperWithoutState_receivesTheContentOfThePage() {
        var result = Compilation.run(processor, HEADER + PANEL + HOME);

        assertTrue(result.errors().isEmpty(), result.errors().toString());
        var link = processor.getLinks().get("Home");
        assertFalse(link.hasErrors(), link.problems().toString());
        assertEquals(List.of("Home"), List.copyOf(link.views().keySet()));

        var home = assertInstanceOf(ElementNode.class, link.viewOf("Home"));
        var panel = assertInstanceOf(ElementNode.class, home.children().getFirst());
        assertEquals(2, panel.children().size());
        assertInstanceOf(TextNode.class, panel.children().getFirst());

        var content = assertInstanceOf(ElementNode.class, panel.children().get(1));
        assertEquals(1, content.events().size());
        var text = assertInstanceOf(TextNode.class, content.children().getFirst());
        var read = assertInstanceOf(VariableExpression.class, text.value());
        assertEquals("count", read.name());
        assertEquals(VariableKind.STATE, read.kind());
    }

    @Test
    void wrapperWithState_keepsTheSlotInItsViewAndTheContentInTheReference() {
        var result = Compilation.run(processor, HEADER + STATEFUL_PANEL + HOME);

        assertTrue(result.errors().isEmpty(), result.errors().toString());
        var link = processor.getLinks().get("Home");
        assertFalse(link.hasErrors(), link.problems().toString());
        assertEquals(List.of("Home", "Panel"), List.copyOf(link.views().keySet()));

        var home = assertInstanceOf(ElementNode.class, link.viewOf("Home"));
        var reference = assertInstanceOf(ComponentReference.class, home.children().getFirst());
        assertEquals("Panel", reference.qualifiedName());
        assertEquals(List.of(new Target.Prop("body")), reference.arguments().getFirst().targets());
        assertInstanceOf(ElementNode.class, reference.arguments().getFirst().value());

        var panel = assertInstanceOf(ElementNode.class, link.viewOf("Panel"));
        assertEquals("body", assertInstanceOf(SlotExpression.class, panel.children().getFirst()).name());
    }

    @Test
    void contentThatIsNeverShown_isOnlyAWarning() {
        var unused = PANEL.replace("div(Text.of(\"title\"), body)", "div(Text.of(\"title\"))");

        var result = Compilation.run(processor, HEADER + unused + HOME);

        assertTrue(result.errors().isEmpty(), result.errors().toString());
        assertEquals(1, result.warnings().size(), result.warnings().toString());
        assertTrue(result.warnings().getFirst().contains("OBS-VIEW-SLOT-UNUSED"), result.warnings().toString());
    }

    @Test
    void contentShownTwice_isAnError() {
        var twice = PANEL.replace("div(Text.of(\"title\"), body)", "div(body, body)");

        var result = Compilation.run(processor, HEADER + twice + HOME);

        assertEquals(1, result.errors().size(), result.errors().toString());
        assertTrue(result.errors().getFirst().contains("OBS-VIEW-SLOT-REPEATED"), result.errors().toString());
        assertTrue(result.errors().getFirst().contains("Component 'Panel' shows the content 'body'"),
                result.errors().toString());
    }

    @Test
    void contentPassedStraightToAnotherComponent_isAnError() {
        var forwarding = PANEL.replace("div(Text.of(\"title\"), body)", "div(new Inner(body))") + """
                class Inner implements ReactiveComponent {
                    ReactiveChild body;
                    Inner(ReactiveChild body) { this.body = body; }
                    public ReactiveView render() { return div(body); }
                }
                """;
        var result = Compilation.run(processor, HEADER + forwarding + HOME);

        assertEquals(1, result.errors().size(), result.errors().toString());
        assertTrue(result.errors().getFirst().contains("OBS-VIEW-SLOT-FORWARDED"), result.errors().toString());
    }

    @Test
    void wrapperWithoutState_isPartOfThePlanOfThePage() {
        Compilation.run(processor, HEADER + PANEL + HOME);

        var link = processor.getLinks().get("Home");
        assertEquals(List.of("Home"), List.copyOf(link.plans().keySet()));

        var page = assertInstanceOf(ElementPlan.class, link.planOf("Home").roots().getFirst());
        var panel = assertInstanceOf(ElementPlan.class, page.children().getFirst());
        assertInstanceOf(StaticText.class, panel.children().getFirst());
        var content = assertInstanceOf(BoundElement.class, panel.children().get(1));
        assertEquals(new Address(0), content.address());
        assertTrue(content.events().stream().anyMatch(EventAttribute::delegated));
        assertTrue(content.hasText());
    }

    @Test
    void wrapperWithState_keepsItsPlan_andGetsTheContentAsAUnitOfTheCaller() {
        var result = Compilation.run(processor, HEADER + STATEFUL_PANEL + HOME);

        assertTrue(result.errors().isEmpty(), result.errors().toString());
        var link = processor.getLinks().get("Home");
        assertEquals(List.of("Home", "Panel"), List.copyOf(link.plans().keySet()));

        var page = assertInstanceOf(ElementPlan.class, link.planOf("Home").roots().getFirst());
        var panel = assertInstanceOf(ComponentPlan.class, page.children().getFirst());
        assertEquals(new BoundaryId(0), panel.id());
        var view = assertInstanceOf(ViewArgument.class, panel.arguments().getFirst());
        var body = assertInstanceOf(FragmentContent.class, view.contents().getFirst());
        assertEquals("body", body.slot());
        assertEquals(UnitKind.SLOT, body.unit().kind());
        assertEquals(new Address(0), assertInstanceOf(BoundElement.class, body.unit().roots().getFirst()).address());

        var shell = assertInstanceOf(BoundElement.class, link.planOf("Panel").roots().getFirst());
        assertEquals(new SlotPlan("body", 0), shell.children().getFirst());
    }
}
