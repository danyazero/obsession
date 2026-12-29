package ua.danyazero.obsession.runtime;

import ua.danyazero.obsession.api.list.Ref;
import ua.danyazero.obsession.api.query.Query;
import ua.danyazero.obsession.api.query.QueryResult;
import ua.danyazero.obsession.api.query.ServerQuery;
import ua.danyazero.obsession.escape.Escape;
import ua.danyazero.obsession.escape.Keys;
import ua.danyazero.obsession.escape.Urls;

import java.io.IOException;
import java.io.OutputStream;
import java.util.*;
import java.util.concurrent.Callable;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

public final class RenderContext {
    private static final System.Logger LOGGER = System.getLogger(RenderContext.class.getName());
    private static final byte[] STATE_OPEN = Html.bytes("<script type=\"application/json\" id=\"o:state\">");
    private static final byte[] FAILURE_OPEN = Html.bytes("<script type=\"application/json\" id=\"o:failure\">");
    private static final byte[] SCRIPT_CLOSE = Html.bytes("</script>");
    private static final byte[] BOUNDARY_CLOSE = Html.bytes("<!--/-->");
    private static final byte[] DEFAULT_PAGE_OPEN = Html.bytes("<template id=\"o:failure-page\"><main>"
            + "<h1>The page cannot be shown</h1>"
            + "<p>An error occurred on the server. Incident: <code>");
    private static final byte[] DEFAULT_PAGE_CLOSE = Html.bytes("</code></p>"
            + "<p><a href=\"\">Load the page again</a></p>"
            + "</main></template>");

    private final Utf8 out;
    private final Dependencies dependencies;
    private final List<StateRecord> states = new ArrayList<>();
    private final Map<String, Object> constants = new LinkedHashMap<>();
    private int depth;
    private Closing top;
    private Closing safe;
    
    public RenderContext(OutputStream out, Dependencies dependencies) {
        this.out = new Utf8(out);
        this.dependencies = dependencies;
    }
    
    public void write(byte[] constant) throws IOException {
        out.write(constant);
    }

    public void constant(String key, Object value) {
        if (constants.containsKey(key)) {
            throw new IllegalArgumentException("The page already has the constant '" + key + "'");
        }
        constants.put(key, value);
    }

    public void stateBlock(StateCodec codec) throws IOException {
        if (depth != 0) {
            throw new IllegalStateException("The state block comes after the last boundary, but " + depth + " boundaries are open");
        }
        if (states.isEmpty() && constants.isEmpty()) return;

        var block = new LinkedHashMap<String, Object>();
        if (!constants.isEmpty()) block.put("c", constants);
        for (var record : states) {
            block.put(Integer.toString(record.ref()), parts(record, codec));
        }

        out.write(STATE_OPEN);
        codec.write(block, new JsonStream(out));
        out.write(SCRIPT_CLOSE);
    }
    
    public void text(Object value) throws IOException {
        var text = textOf(value);
        if (text != null) Escape.text(text, out);
    }

    public void attribute(String name, Object value) throws IOException {
        var text = textOf(value);
        if (text != null) quoted(name, text);
    }

    public void urlAttribute(String name, Object value) throws IOException {
        var text = textOf(value);
        if (text != null) quoted(name, Urls.safe(text));
    }

    public void classAttribute(String name, Object value) throws IOException {
        var text = textOf(value);
        if (text != null &&!text.isEmpty()) quoted(name, text);
    }

    public void booleanAttribute(String name, boolean value) throws IOException {
        if (value) out.append(' ').append(name);
    }

    public void style(String name, Object value) throws IOException {
        var text = textOf(value);
        if (text == null) return;

        out.append(name).append(':');
        Escape.style(text, out);
        out.append(';');
    }

    public void open(Boundary at) throws IOException {
        safePoint();
        out.append("<!--$");
        place(at);
        out.append("-->");
        opened();
    }

    public void open(Boundary at, String hash, Consumer<State> writer) throws IOException {
        safePoint();
        var state = new State();
        writer.accept(state);

        out.append("<!--$").append(hash);
        place(at);
        if (!state.isEmpty()) {
            var ref = states.size();
            states.add(state.record(ref));
            out.append(" ref=").append(Integer.toString(ref));
        }
        out.append("-->");
        opened();
    }

    public void openContent(String hash, int id) throws IOException {
        safePoint();
        out.append("<!--&").append(hash).append(" id=").append(Integer.toString(id)).append("-->");
        opened();
    }

    public void close() throws IOException {
        if (top == null || !top.boundary()) {
            throw new IllegalStateException(top == null
                    ? "There is no open boundary to close"
                    : "A boundary closes, but a pushed closing text is on the top of the stack");
        }
        out.write(BOUNDARY_CLOSE);
        top = top.below();
        depth--;
        safePoint();
    }

    public void push(byte[] closing) {
        top = new Closing(closing, false, top);
    }

    public void pop() {
        if (top == null || top.boundary()) {
            throw new IllegalStateException(top == null
                    ? "There is no pushed closing text to pop"
                    : "A pushed closing text pops, but an open boundary is on the top of the stack");
        }
        top = top.below();
    }

    public void flush() throws IOException {
        safePoint();
        out.flush();
    }

    public void end() throws IOException {
        if (top != null) {
            throw new IllegalStateException(top.boundary()
                    ? "The document ends after the last boundary, but " + depth + " boundaries are open"
                    : "The document ends, but a pushed closing text is not popped");
        }
        safePoint();
    }

    public void discard() {
        if (top != null) {
            throw new IllegalStateException("The output after the last safe point is discarded only when no boundary and no pushed closing text is open");
        }
        out.discard();
    }

    public String fail(Throwable exception, StateCodec codec) throws IOException {
        var broken = out.failure();
        if (broken != null) {
            if (broken != exception) broken.addSuppressed(exception);
            throw broken;
        }

        var id = UUID.randomUUID().toString();
        LOGGER.log(System.Logger.Level.ERROR, "The render of the page failed, incident " + id, exception);

        unwind();
        out.write(FAILURE_OPEN);
        new JsonStream(out).write(FailureRecord.json(id, exception, codec));
        out.write(SCRIPT_CLOSE);
        out.write(DEFAULT_PAGE_OPEN);
        Escape.text(id, out);
        out.write(DEFAULT_PAGE_CLOSE);
        safePoint();

        return id;
    }

    void unwind() throws IOException {
        out.discard();
        for (var closing = safe; closing != null; closing = closing.below()) {
            out.write(closing.text());
        }
        top = null;
        depth = 0;
        safePoint();
    }

    public List<StateRecord> states() {
        return Collections.unmodifiableList(states);
    }

    public <T> T dependency(Class<T> type) {
        var dependency = dependencies.get(type);
        if (dependency == null) {
            throw new IllegalStateException("A loader or a query needs a dependency of type " + type.getName() + ", and the application does not give one");
        }

        return dependency;
    }

    public <T> void query(String name, Query<T> query, Callable<T> call) {
        query(name, query, () -> true, call);
    }

    public <T> void query(String name, Query<T> query, BooleanSupplier enabled, Callable<T> call) {
        ((ServerQuery<T>) query).finish(run(name, enabled, call));
    }

    public Keys keys() {
        return new Keys();
    }

    public <T> Ref<T> ref(T item, int index, int size) {
        return new RowRef<>(item, index, size);
    }

    public int depth() {
        return depth;
    }

    private static <T> QueryResult<T> run(String name, BooleanSupplier enabled, Callable<T> call) {
        try {
            return enabled.getAsBoolean()
                    ? new QueryResult.Value<>(call.call())
                    : new QueryResult.Skipped<>();
        } catch (Exception e) {
            if (e instanceof InterruptedException) Thread.currentThread().interrupt();

            return new QueryResult.Failure<>(Incident.log(LOGGER, "The query " + name, e), e);
        }
    }

    private void opened() throws IOException {
        top = new Closing(BOUNDARY_CLOSE, true, top);
        depth++;
        safePoint();
    }

    private void safePoint() throws IOException {
        out.handOver();
        safe = top;
    }

    private static Map<String, Object> parts(StateRecord record, StateCodec codec) {
        var parts = new LinkedHashMap<String, Object>();
        if (!record.state().isEmpty()) parts.put("s", record.state());
        if (!record.props().isEmpty()) parts.put("p", record.props());
        var queries = QueryRecord.of(record.queries(), codec);
        if (!queries.isEmpty()) parts.put("q", queries);

        return parts;
    }

    private void place(Boundary at) throws IOException {
        switch (at) {
            case Boundary.Id(var id) -> out.append(" id=").append(Integer.toString(id));
            case Boundary.Key(var key) -> out.append(" k=").append(key);
        }
    }

    private void quoted(String name, String value) throws IOException {
        out.append(' ').append(name).append("=\"");
        Escape.attribute(value, out);
        out.append('"');
    }

    private static String textOf(Object value) {
        return value == null ? null : String.valueOf(value);
    }
}
