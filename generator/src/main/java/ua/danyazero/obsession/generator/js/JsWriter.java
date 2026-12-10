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

    public JsWriter next(String text) {
        close(text);
        depth++;

        return this;
    }

    public static String string(String value) {
        var literal = new StringBuilder(value.length() + 2).append('"');
        for (int i = 0; i < value.length(); i++) {
            var c = value.charAt(i);
            switch (c) {
                case '"' -> literal.append("\\\"");
                case '\\' -> literal.append("\\\\");
                case '\n' -> literal.append("\\n");
                case '\r' -> literal.append("\\r");
                case '\t' -> literal.append("\\t");
                default -> {
                    if (c < 0x20 || c == '\u2028' || c == '\u2029' || isLoneSurrogate(value, i)) {
                        literal.append(String.format("\\u%04x", (int) c));
                    } else {
                        literal.append(c);
                    }
                }
            }
        }

        return literal.append('"').toString();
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

    public JsWriter dedent() {
        if (depth == 0) {
            throw new IllegalStateException("There is no open block to end");
        }
        depth--;

        return this;
    }

    public String text() {
        return out.toString();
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

    private static boolean isLoneSurrogate(String value, int i) {
        var c = value.charAt(i);
        if (Character.isHighSurrogate(c)) {
            return i + 1 >= value.length() || !Character.isLowSurrogate(value.charAt(i + 1));
        }
        if (Character.isLowSurrogate(c)) {
            return i == 0 || !Character.isHighSurrogate(value.charAt(i - 1));
        }

        return false;
    }
}
