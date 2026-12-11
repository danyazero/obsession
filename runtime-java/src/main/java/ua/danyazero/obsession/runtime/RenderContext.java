package ua.danyazero.obsession.runtime;

import ua.danyazero.obsession.api.list.Ref;
import ua.danyazero.obsession.escape.Escape;
import ua.danyazero.obsession.escape.Keys;
import ua.danyazero.obsession.escape.Urls;

import java.io.IOException;
import java.io.OutputStream;
import java.util.*;
import java.util.function.Consumer;

public final class RenderContext {
    private static final byte[] STATE_OPEN = Html.bytes("<script type=\"application/json\" id=\"o:state\">");
    private static final byte[] STATE_CLOSE = Html.bytes("</script>");

    private final Utf8 out;
    private final Dependencies dependencies;
    private final List<StateRecord> states = new ArrayList<>();
    private int depth;
    
    public RenderContext(OutputStream out, Dependencies dependencies) {
        this.out = new Utf8(out);
        this.dependencies = dependencies;
    }
    
    public void write(byte[] constant) throws IOException {
        out.write(constant);
    }

    public void stateBlock(StateCodec codec) throws IOException {
        if (depth != 0) {
            throw new IllegalStateException("The state block comes after the last boundary, but " + depth + " boundaries are open");
        }
        if (states.isEmpty()) return;

        var block = new LinkedHashMap<String, Object>();
        for (var record : states) {
            block.put(Integer.toString(record.ref()), parts(record));
        }

        out.write(STATE_OPEN);
        Escape.json(codec.encode(block), out);
        out.write(STATE_CLOSE);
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
        depth++;
        safePoint();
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
        depth++;
        safePoint();
    }

    public void openContent(String hash, int id) throws IOException {
        safePoint();
        out.append("<!--&").append(hash).append(" id=").append(Integer.toString(id)).append("-->");
        depth++;
        safePoint();
    }

    public void close() throws IOException {
        if (depth == 0) {
            throw new IllegalStateException("There is no open boundary to close");
        }
        out.append("<!--/-->");
        depth--;
        safePoint();
    }

    public void flush() throws IOException {
        out.flush();
    }

    public void end() throws IOException {
        if (depth != 0) {
            throw new IllegalStateException("The document ends after the last boundary, but " + depth + " boundaries are open");
        }
        safePoint();
    }

    public List<StateRecord> states() {
        return Collections.unmodifiableList(states);
    }

    public <T> T dependency(Class<T> type) {
        var dependency = dependencies.get(type);
        if (dependency == null) {
            throw new IllegalStateException("A loader needs a dependency of type " + type.getName() + ", and the application does not give one");
        }

        return dependency;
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

    private void safePoint() throws IOException {
        out.handOver();
    }

    private static Map<String, Object> parts(StateRecord record) {
        var parts = new LinkedHashMap<String, Object>();
        if (!record.state().isEmpty()) parts.put("s", record.state());
        if (!record.props().isEmpty()) parts.put("p", record.props());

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
