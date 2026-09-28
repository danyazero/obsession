package ua.danyazero;

final class Type {
    private Type() {
    }

    public static void write(StringBuilder out, String type, String... folded) {
        out.append(type);

        if (folded.length == 0) return;

        for (String parameter : folded) {
            out.append('<').append(parameter);
        }

        out.repeat(">", folded.length);
    }
}
