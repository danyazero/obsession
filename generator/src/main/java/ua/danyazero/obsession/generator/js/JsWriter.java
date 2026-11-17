package ua.danyazero.obsession.generator.js;

public final class JsWriter {

    private static final String INDENT = "  ";

    private final StringBuilder out = new StringBuilder();

    private int depth;
    private int line;
    private int column;

    public JsWriter write(String text) {
        for (int i = 0; i < text.length(); i++) {
            if (isLineBreak(text.charAt(i))) {
                throw new IllegalArgumentException("Text has a line break: " + text);
            }
        }
        if (text.isEmpty()) return this;

        if (column == 0) {
            out.repeat(INDENT, depth);
            column = INDENT.length() * depth;
        }
        out.append(text);
        column += text.length();

        return this;
    }

    public JsWriter line(String text) {
        return write(text).newLine();
    }

    public JsWriter newLine() {
        out.append('\n');
        line++;
        column = 0;

        return this;
    }

    public JsWriter open(String head) {
        line(head);
        depth++;

        return this;
    }

    public JsWriter close(String tail) {
        if (depth == 0) {
            throw new IllegalStateException("There is no open block to close with: " + tail);
        }
        depth--;

        return line(tail);
    }

    public int line() {
        return line;
    }

    public int column() {
        return column;
    }

    public String finish() {
        if (depth != 0) {
            throw new IllegalStateException(depth + " blocks are not closed");
        }
        if (column != 0) newLine();

        return out.toString();
    }

    private boolean isLineBreak(char c) {
        return c == '\n' || c == '\r' || c == '\u2028' || c == '\u2029';
    }
}
