package ua.danyazero.obsession.api.diagnostics;

public enum ErrorCode {
    VALUE_UNSUPPORTED(
            "%s cannot be written where a value is expected. A value may be a literal, a field or local read, "
            + "an operator, a ternary, a record accessor, or a call from the supported set.");

    ErrorCode(String template) {
        this.template = template;
    }

    private final String template;

    public String id() {
        return "OBS-" + name().replace('_', '-');
    }

    public String format(Object... args) {
        return id() + ": " + template.formatted(args);
    }
}
