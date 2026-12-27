package ua.danyazero.obsession.runtime;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

public class RenderContextTest {

    private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    private final RenderContext ctx = new RenderContext(bytes, new Dependencies() {
        @Override
        public <T> T get(Class<T> type) {
            return null;
        }
    });

    @Test
    void dependency_isWhatTheApplicationGives_forItsType() {
        var context = new RenderContext(bytes, new Dependencies() {
            @Override
            public <T> T get(Class<T> type) {
                return type == String.class ? type.cast("service") : null;
            }
        });

        assertEquals("service", context.dependency(String.class));
    }

    @Test
    void dependencyThatTheApplicationDoesNotGive_isAnError_thatNamesTheType() {
        var thrown = assertThrows(IllegalStateException.class, () -> ctx.dependency(Integer.class));

        assertTrue(thrown.getMessage().contains("java.lang.Integer"), thrown.getMessage());
    }

    @Test
    void constantAndText_goToTheStreamInOrder() throws IOException {
        ctx.write(Html.bytes("<p>"));
        ctx.text("a < b & c");
        ctx.write(Html.bytes("</p>"));

        assertEquals("<p>a &lt; b &amp; c</p>", html());
    }

    @Test
    void text_ofANumber_isWrittenAsJavaWritesIt_andNullWritesNothing() throws IOException {
        ctx.text(42);
        ctx.text(0.5);
        ctx.text(null);
        ctx.text("");

        assertEquals("420.5", html());
    }

    @Test
    void text_isUtf8_includingASurrogatePair() throws IOException {
        ctx.text("їжак 😀");
        ctx.end();

        assertArrayEquals("їжак 😀".getBytes(StandardCharsets.UTF_8), bytes.toByteArray());
    }

    @Test
    void loneSurrogate_isAQuestionMark_likeStringGetBytes() throws IOException {
        var text = "a\uD83Db\uDE00";
        ctx.text(text);
        ctx.end();

        assertArrayEquals(text.getBytes(StandardCharsets.UTF_8), bytes.toByteArray());
    }

    @Test
    void attributes_followTheRulesOfTheirKind() throws IOException {
        ctx.attribute("title", "\"x\" & y");
        ctx.attribute("alt", null);
        ctx.classAttribute("class", "");
        ctx.classAttribute("class", "big");
        ctx.booleanAttribute("disabled", false);
        ctx.booleanAttribute("hidden", true);

        assertEquals(" title=\"&quot;x&quot; &amp; y\" class=\"big\" hidden", html());
    }

    @Test
    void urlAttribute_writesAnUnsafeSchemeAsAboutInvalid_andNullWritesNothing() throws IOException {
        ctx.urlAttribute("href", "/a?x=1&y=2");
        ctx.urlAttribute("href", "javascript:alert(1)");
        ctx.urlAttribute("src", null);

        assertEquals(" href=\"/a?x=1&amp;y=2\" href=\"about:invalid\"", html());
    }

    @Test
    void style_writesOneDeclaration_andNullWritesNothing() throws IOException {
        ctx.style("--w", "10px");
        ctx.style("--h", null);
        ctx.style("--n", 3);

        assertEquals("--w:10px;--n:3;", html());
        assertThrows(IllegalArgumentException.class, () -> ctx.style("--x", "1px; color: red"));
    }

    @Test
    void boundaries_ofAListAndARow_haveNoHash() throws IOException {
        ctx.open(Boundary.id(2));
        ctx.open(Boundary.key(ctx.keys().next("a b")));
        ctx.close();
        ctx.close();

        assertEquals("<!--$ id=2--><!--$ k=a~0020b--><!--/--><!--/-->", html());
    }

    @Test
    void component_writesItsHash_andARefForItsState() throws IOException {
        ctx.open(Boundary.id(0), "k3f9a", s -> s.state("count", 1));
        ctx.open(Boundary.key("t1"), "h77c1", s -> s.state("open", false));
        ctx.close();
        ctx.close();

        assertEquals("<!--$k3f9a id=0 ref=0--><!--$h77c1 k=t1 ref=1--><!--/--><!--/-->", html());
        assertEquals(List.of(new StateRecord(0, Map.of("count", 1), Map.of(), Map.of()), new StateRecord(1, Map.of("open", false), Map.of(), Map.of())), ctx.states());
    }

    @Test
    void componentWithoutState_hasNoRef_andTakesNoNumber() throws IOException {
        ctx.open(Boundary.id(0), "k3f9a", s -> { });
        ctx.open(Boundary.id(1), "h77c1", s -> s.state("open", true));
        ctx.close();
        ctx.close();

        assertEquals("<!--$k3f9a id=0--><!--$h77c1 id=1 ref=0--><!--/--><!--/-->", html());
    }

    @Test
    void stateRecord_keepsTheOrderOfTheFields_andANullValue() throws IOException {
        ctx.open(Boundary.id(0), "k3f9a", s -> {
            s.state("b", null);
            s.state("a", 1);
        });

        assertEquals(List.of("b", "a"), List.copyOf(ctx.states().getFirst().state().keySet()));
        assertThrows(IllegalArgumentException.class, () -> ctx.open(Boundary.id(1), "h77c1", s -> {
            s.state("a", 1);
            s.state("a", 2);
        }));
    }

    @Test
    void slotContent_hasTheHashOfTheCaller() throws IOException {
        ctx.openContent("k3f9a", 1);
        ctx.close();

        assertEquals("<!--&k3f9a id=1--><!--/-->", html());
    }

    @Test
    void depth_countsTheOpenBoundaries_andCloseWithoutOpenIsRejected() throws IOException {
        ctx.open(Boundary.id(0));
        ctx.openContent("k3f9a", 1);
        assertEquals(2, ctx.depth());

        ctx.close();
        ctx.close();
        assertEquals(0, ctx.depth());
        assertThrows(IllegalStateException.class, ctx::close);
    }

    @Test
    void negativeBoundaryId_isRejected() {
        assertThrows(IllegalArgumentException.class, () -> Boundary.id(-1));
    }

    @Test
    void ref_givesTheItemAndItsPlace_andCannotChangeTheList() {
        var ref = ctx.ref("a", 1, 3);

        assertEquals("a", ref.get());
        assertEquals(1, ref.index());
        assertFalse(ref.isFirst());
        assertFalse(ref.isLast());
        assertTrue(ctx.ref("b", 0, 3).isFirst());
        assertTrue(ctx.ref("c", 2, 3).isLast());
        assertThrows(UnsupportedOperationException.class, ref::remove);
        assertThrows(UnsupportedOperationException.class, () -> ref.update("x"));
    }

    @Test
    void eachCallOfKeys_startsANewCount() {
        assertEquals("a", ctx.keys().next("a"));
        assertEquals("a", ctx.keys().next("a"));
    }

    @Test
    void propsWithoutState_alsoTakeARef() throws IOException {
        ctx.open(Boundary.id(0), "k3f9a", s -> s.prop("label", "a"));
        ctx.close();

        assertEquals("<!--$k3f9a id=0 ref=0--><!--/-->", html());
        assertEquals(List.of(new StateRecord(0, Map.of(), Map.of("label", "a"), Map.of())), ctx.states());
    }

    @Test
    void markup_goesToTheStream_onlyAtASafePoint() throws IOException {
        var stream = new Recording();
        var context = new RenderContext(stream, NO_DEPENDENCIES);

        context.write(Html.bytes("<main>"));
        assertEquals(List.of(), stream.writes);

        context.open(Boundary.id(0), "k3f9a", s -> { });
        context.write(Html.bytes("<p>"));
        context.text("a");
        context.write(Html.bytes("</p>"));
        assertEquals(List.of("<main>", "<!--$k3f9a id=0-->"), stream.writes);

        context.close();
        context.write(Html.bytes("</main>"));
        context.end();
        assertEquals(List.of("<main>", "<!--$k3f9a id=0-->", "<p>a</p><!--/-->", "</main>"), stream.writes);
    }

    @Test
    void eachOpeningComment_isASafePoint_beforeAndAfterIt() throws IOException {
        var stream = new Recording();
        var context = new RenderContext(stream, NO_DEPENDENCIES);

        context.write(Html.bytes("<ul>"));
        context.open(Boundary.key("a"));
        context.write(Html.bytes("<li>"));
        context.openContent("k3f9a", 1);
        context.close();
        context.write(Html.bytes("</li>"));
        context.close();

        assertEquals(List.of("<ul>", "<!--$ k=a-->", "<li>", "<!--&k3f9a id=1-->", "<!--/-->", "</li><!--/-->"), stream.writes);
    }

    @Test
    void flush_givesTheBufferToTheStream_andFlushesIt() throws IOException {
        var stream = new Recording();
        var context = new RenderContext(stream, NO_DEPENDENCIES);

        context.write(Html.bytes("<head></head>"));
        context.flush();

        assertEquals(List.of("<head></head>"), stream.writes);
        assertEquals(1, stream.flushes);
    }

    @Test
    void safePointWithAnEmptyBuffer_writesNothing() throws IOException {
        var stream = new Recording();
        var context = new RenderContext(stream, NO_DEPENDENCIES);

        context.open(Boundary.id(0));
        context.close();
        context.end();

        assertEquals(List.of("<!--$ id=0-->", "<!--/-->"), stream.writes);
    }

    @Test
    void markupLargerThanTheBuffer_isWrittenWhole() throws IOException {
        var text = "ї".repeat(10_000) + "😀";
        ctx.write(Html.bytes("<p>"));
        ctx.text(text);

        assertEquals("<p>" + text, html());
    }

    @Test
    void end_withAnOpenBoundary_isRejected() throws IOException {
        ctx.open(Boundary.id(0));

        assertThrows(IllegalStateException.class, ctx::end);
    }

    private static final Dependencies NO_DEPENDENCIES = new Dependencies() {
        @Override
        public <T> T get(Class<T> type) {
            return null;
        }
    };

    private static final class Recording extends OutputStream {
        private final List<String> writes = new ArrayList<>();
        private int flushes;

        @Override
        public void write(int b) {
            throw new AssertionError("The render context writes its buffer, not one byte");
        }

        @Override
        public void write(byte[] bytes, int offset, int length) {
            writes.add(new String(bytes, offset, length, StandardCharsets.UTF_8));
        }

        @Override
        public void flush() {
            flushes++;
        }
    }

    private String html() throws IOException {
        ctx.end();
        return bytes.toString(StandardCharsets.UTF_8);
    }
}
