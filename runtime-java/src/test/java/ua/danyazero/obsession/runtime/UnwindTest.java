package ua.danyazero.obsession.runtime;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

public class UnwindTest {

    private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    private final RenderContext ctx = new RenderContext(bytes, new Dependencies() {
        @Override
        public <T> T get(Class<T> type) {
            return null;
        }
    });

    @Test
    void failureInsideAChild_discardsTheRestOfTheChild_andClosesTheChildTheElementsAndTheParent() throws IOException {
        ctx.open(Boundary.id(0), "k3f9a", s -> { });
        ctx.write(Html.bytes("<main><section>"));
        ctx.push(Html.bytes("</section></main>"));
        ctx.open(Boundary.id(1), "h77c1", s -> { });
        ctx.write(Html.bytes("<p>"));
        ctx.text("not complete");

        ctx.unwind();

        assertEquals("<!--$k3f9a id=0--><main><section><!--$h77c1 id=1-->"
                     + "<!--/--></section></main><!--/-->", html());
    }

    @Test
    void failureBeforeTheChildOpens_discardsTheElementsOfItsPlace_andTheirClosingText() throws IOException {
        ctx.open(Boundary.id(0), "k3f9a", s -> { });
        ctx.write(Html.bytes("<main>"));
        ctx.push(Html.bytes("</main>"));

        ctx.unwind();

        assertEquals("<!--$k3f9a id=0--><!--/-->", html());
    }

    @Test
    void failureAfterAPop_stillClosesTheElementsThatWereOpenAtTheSafePoint() throws IOException {
        ctx.open(Boundary.id(0));
        ctx.write(Html.bytes("<ul>"));
        ctx.push(Html.bytes("</ul>"));
        ctx.open(Boundary.key("a"));
        ctx.close();
        ctx.pop();
        ctx.write(Html.bytes("</ul><p>"));

        ctx.unwind();

        assertEquals("<!--$ id=0--><ul><!--$ k=a--><!--/--></ul><!--/-->", html());
    }

    @Test
    void failureOutsideAllBoundaries_discardsOnlyThePendingMarkup() throws IOException {
        ctx.write(Html.bytes("<head></head><body>"));
        ctx.flush();
        ctx.write(Html.bytes("<p>"));

        ctx.unwind();

        assertEquals("<head></head><body>", html());
    }

    @Test
    void afterUnwind_theStackIsEmpty_andTheDocumentCanContinue() throws IOException {
        ctx.open(Boundary.id(0));
        ctx.openContent("k3f9a", 1);
        ctx.push(Html.bytes("</div>"));

        ctx.unwind();
        ctx.write(Html.bytes("</body>"));

        assertEquals(0, ctx.depth());
        assertEquals("<!--$ id=0--><!--&k3f9a id=1--><!--/--><!--/--></body>", html());
    }

    @Test
    void unwind_dropsAHalfWrittenSurrogatePair() throws IOException {
        ctx.open(Boundary.id(0));
        ctx.text("a\uD83D");

        ctx.unwind();
        ctx.text("b");

        assertEquals("<!--$ id=0--><!--/-->b", html());
    }

    @Test
    void discard_dropsTheMarkupAfterTheLastSafePoint_andTheDocumentStartsAgain() throws IOException {
        ctx.write(Html.bytes("<!DOCTYPE html><head><title>"));
        ctx.text("half");

        ctx.discard();
        ctx.write(Html.bytes("<!DOCTYPE html><head>"));
        ctx.flush();

        assertEquals("<!DOCTYPE html><head>", html());
    }

    @Test
    void discard_isRejected_whenABoundaryOrAClosingTextIsOpen() throws IOException {
        ctx.push(Html.bytes("</main>"));
        assertThrows(IllegalStateException.class, ctx::discard);
        ctx.pop();

        ctx.open(Boundary.id(0));
        assertThrows(IllegalStateException.class, ctx::discard);
    }

    @Test
    void closeAndPop_mustMatchTheTopOfTheStack() throws IOException {
        assertThrows(IllegalStateException.class, ctx::pop);

        ctx.open(Boundary.id(0));
        assertThrows(IllegalStateException.class, ctx::pop);

        ctx.push(Html.bytes("</div>"));
        assertThrows(IllegalStateException.class, ctx::close);
        assertThrows(IllegalStateException.class, ctx::end);

        ctx.pop();
        ctx.close();
        ctx.end();
    }

    private String html() throws IOException {
        ctx.end();
        return bytes.toString(StandardCharsets.UTF_8);
    }
}
