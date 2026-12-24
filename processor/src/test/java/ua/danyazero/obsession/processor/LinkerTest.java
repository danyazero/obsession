package ua.danyazero.obsession.processor;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.expression.CallbackCall;
import ua.danyazero.obsession.blueprint.expression.ComponentReference;
import ua.danyazero.obsession.blueprint.expression.ElementNode;
import ua.danyazero.obsession.blueprint.expression.HandlerExpression;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class LinkerTest {
    private static final String HEADER = """
            import static ua.danyazero.obsession.api.elements.ReactiveElements.div;
            import ua.danyazero.obsession.api.State;
            import ua.danyazero.obsession.api.Text;
            import ua.danyazero.obsession.api.component.*;
            import ua.danyazero.obsession.api.view.*;
            """;

    private static final String WRAPPER = """
            class Wrapper implements ReactiveComponent {
                Runnable onPress;
                Wrapper(Runnable onPress) { this.onPress = onPress; }
                public ReactiveView render() { return div(new Leaf(onPress)); }
            }
            class Leaf implements ReactiveComponent {
                @State int n;
                Runnable onPress;
                Leaf(Runnable onPress) { this.onPress = onPress; }
                public ReactiveView render() { return div(Text.of(n)); }
            }
            """;

    private static final String HOME = """
            @ua.danyazero.obsession.api.Page(path = "/")
            class Home implements ReactiveComponent {
                @State int done;
                public ReactiveView render() { return div(new Wrapper(() -> done++), Text.of(done)); }
            }
            """;

    private static final String CYCLE = """
            @ua.danyazero.obsession.api.Page(path = "/")
            class A implements ReactiveComponent {
                public ReactiveView render() { return div(new B()); }
            }
            class B implements ReactiveComponent {
                public ReactiveView render() { return div(new A()); }
            }
            """;

    private static final String BROKEN = """
            class Broken implements ReactiveComponent {
                public ReactiveView render() { System.out.println(); return div(Text.of("x")); }
            }
            """;

    private static final String HOME_WITH_BROKEN = """
            @ua.danyazero.obsession.api.Page(path = "/")
            class Home implements ReactiveComponent {
                public ReactiveView render() { return div(new Broken()); }
            }
            """;

    private static final String LABEL = """
            @ua.danyazero.obsession.api.Page(path = "/")
            class Home implements ReactiveComponent {
                public ReactiveView render() { return div(new Label()); }
            }
            class Label implements ReactiveComponent {
                String text = "hi";
                public ReactiveView render() { return div(Text.of(text)); }
            }
            """;

    private static final String BUTTON = """
            @ua.danyazero.obsession.api.Page(path = "/")
            class Home implements ReactiveComponent {
                @State int done;
                public ReactiveView render() { return div(new Button(() -> done++), Text.of(done)); }
            }
            class Button implements ReactiveComponent {
                Runnable onPress;
                Button(Runnable onPress) { this.onPress = onPress; }
                public ReactiveView render() { return div(a -> a.onClick(() -> onPress.run())); }
            }
            """;

    private final ObsessionProcessor processor = new ObsessionProcessor();

    @Test
    void page_isLinkedWithTheComponentsItUses() {
        var result = Compilation.run(processor, HEADER + WRAPPER + HOME);

        assertTrue(result.errors().isEmpty(), result.errors().toString());
        var link = processor.getLinks().get("Home");
        assertFalse(link.hasErrors(), link.problems().toString());
        assertEquals(List.of("Home", "Leaf"), List.copyOf(link.views().keySet()));
    }

    @Test
    void callbackOfAPage_travelsThroughAPlacedComponentToTheBoundary() {
        Compilation.run(processor, HEADER + WRAPPER + HOME);

        var home = assertInstanceOf(ElementNode.class, processor.getLinks().get("Home").viewOf("Home"));
        var wrapperView = assertInstanceOf(ElementNode.class, home.children().getFirst());
        var leaf = assertInstanceOf(ComponentReference.class, wrapperView.children().getFirst());

        assertEquals("Leaf", leaf.qualifiedName());
        assertInstanceOf(HandlerExpression.class, leaf.arguments().getFirst().value());
    }

    @Test
    void componentWithoutPage_isLinkedOnlyIfItHasState() {
        Compilation.run(processor, HEADER + WRAPPER + HOME.replace("@ua.danyazero.obsession.api.Page(path = \"/\")", ""));

        assertEquals(List.of("Home", "Leaf"), List.copyOf(processor.getLinks().keySet()));
    }

    @Test
    void linkProblemOfAComponentWithState_isReportedOneTime() {
        var result = Compilation.run(processor, HEADER + """
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    public ReactiveView render() { return div(new Panel()); }
                }
                class Panel implements ReactiveComponent {
                    @State int n;
                    public ReactiveView render() { return div(Text.of(n), new Loop()); }
                }
                class Loop implements ReactiveComponent {
                    public ReactiveView render() { return div(new Loop()); }
                }
                """);

        assertEquals(1, result.errors().size(), result.errors().toString());
        assertTrue(result.errors().getFirst().contains("OBS-LINK-COMPONENT-CYCLE"), result.errors().toString());
        assertTrue(processor.getLinks().get("Home").hasErrors());
        assertTrue(processor.getLinks().get("Panel").hasErrors());
    }

    @Test
    void linkProblem_isReportedOnThePage_withTheTrail() {
        var result = Compilation.run(processor, HEADER + CYCLE);

        assertEquals(1, result.errors().size(), result.errors().toString());
        var error = result.errors().getFirst();
        assertTrue(error.contains("A -> B -> A"), error);
        assertTrue(error.contains("at B ("), error);
        assertTrue(error.contains("at A ("), error);
    }

    @Test
    void pageThatUsesAPoisonedComponent_doesNotReportItAgain() {
        var result = Compilation.run(processor, HEADER + BROKEN + HOME_WITH_BROKEN);

        assertEquals(1, result.errors().size(), result.errors().toString());
        assertTrue(processor.getLinks().get("Home").hasErrors());
    }

    @Test
    void componentThatReadsAPlainField_isAnError() {
        var result = Compilation.run(processor, HEADER + LABEL);

        assertEquals(1, result.errors().size(), result.errors().toString());
        var error = result.errors().getFirst();
        assertTrue(error.contains("OBS-LINK-FIELD-WITHOUT-STATE"), error);
        assertTrue(error.contains("Add @State to the field"), error);
        assertTrue(error.contains("at Label ("), error);
        assertEquals(List.of("Home", "Label"), List.copyOf(processor.getLinks().get("Home").views().keySet()));
    }

    @Test
    void callOfACallback_inAPlacedComponent_callsTheHandlerOfTheParent() {
        var result = Compilation.run(processor, HEADER + BUTTON);

        assertTrue(result.errors().isEmpty(), result.errors().toString());
        var home = assertInstanceOf(ElementNode.class, processor.getLinks().get("Home").viewOf("Home"));
        var button = assertInstanceOf(ElementNode.class, home.children().getFirst());
        var onClick = assertInstanceOf(HandlerExpression.class, button.events().getFirst().handler());
        var call = assertInstanceOf(CallbackCall.class, onClick.body());

        assertInstanceOf(HandlerExpression.class, call.callback());
    }
}
