package ua.danyazero;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

public class EventsCodegenTest {

    private final Problems problems = new Problems();

    @Test
    void delegatedEvent_carriesTheFlagAsItsOwnElementOfEveryAnnotation() {
        var source = generated(new EventsReader.Event("onClick", "onclick", "click", true));

        var annotation = "@AttributeDetails(value = \"onclick\", jsValue = \"click\", type = AttributeType.EVENT, delegated = true)";
        assertEquals(6, source.split("public [^\n]*S onClick\\(", -1).length - 1);
        assertEquals(6, source.split(Pattern.quote(annotation), -1).length - 1);
    }

    @Test
    void event_takesAHandlerOfTheEventOfItsElement() {
        var source = generated(new EventsReader.Event("onKeyUp", "onkeyup", "keyup", true));

        assertTrue(source.contains("public S onKeyUp(BrowserEventHandler<T> handler) { return self(); }"), source);
        assertTrue(source.contains("public <A> S onKeyUp(UnaryHandler<A> handler) { return self(); }"), source);
    }

    @Test
    void eventThatDoesNotBubble_writesNoFlag() {
        var source = generated(new EventsReader.Event("onFocus", "onfocus", "focus", false));

        assertFalse(source.contains("delegated"));
        assertTrue(source.contains("jsValue = \"focus\", type = AttributeType.EVENT)"));
        assertFalse(problems.hasErrors());
    }

    @Test
    void mount_isDeclaredOneTimeForAllEvents() {
        var source = generated(
                new EventsReader.Event("onClick", "onclick", "click", true),
                new EventsReader.Event("onFocus", "onfocus", "focus", false));

        assertEquals(2, source.split("type = AttributeType.WIDGET", -1).length - 1);
        assertTrue(source.contains("public S mount(Function<T, Widget> widget) { return self(); }"), source);
        assertTrue(source.contains("public <W extends Widget> S mount(WidgetRef<W> ref, Function<T, W> widget) { return self(); }"), source);
    }

    @Test
    void eventsOfTheSpecification_declareTheFlag() {
        var events = EventsReader.read();

        assertFalse(events.isEmpty());
        assertTrue(events.stream().filter(it -> it.method().equals("onClick")).findFirst().orElseThrow().delegated());
    }

    @Test
    void eventThatDoesNotBubble_isNotDelegated() {
        var direct = EventsReader.read().stream().filter(it -> !it.delegated()).map(EventsReader.Event::method).toList();

        assertEquals(List.of("onFocus", "onBlur"), direct);
    }

    private String generated(EventsReader.Event... events) {
        return EventsCodegen.generate(List.of(events), problems).render();
    }
}
