package ua.danyazero.obsession.processor;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class PlansTest {
    private static final String HEADER = """
            import static ua.danyazero.obsession.api.elements.ReactiveElements.div;
            import ua.danyazero.obsession.api.State;
            import ua.danyazero.obsession.api.Text;
            import ua.danyazero.obsession.api.component.*;
            import ua.danyazero.obsession.api.view.*;
            """;

    private final ObsessionProcessor processor = new ObsessionProcessor();

    @Test
    void conditionInTheView_isReportedAsAnError_andDoesNotCrashTheCompiler() {
        var result = Compilation.run(processor, HEADER + """
                @ua.danyazero.obsession.api.Page
                class Home implements ReactiveComponent {
                    @State int count;
                    public ReactiveView render() {
                        return div(count > 0 ? div(Text.of("yes")) : div(Text.of("no")));
                    }
                }
                """);

        assertEquals(1, result.errors().size(), result.errors().toString());
        assertTrue(result.errors().getFirst().contains("ConditionExpression"), result.errors().toString());
        assertTrue(processor.getLinks().get("Home").plans().isEmpty());
    }
}
