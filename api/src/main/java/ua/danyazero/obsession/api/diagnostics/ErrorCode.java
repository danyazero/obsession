package ua.danyazero.obsession.api.diagnostics;

public enum ErrorCode {
    ;

    ErrorCode(String id, String template) {
        this.id = id;
        this.template = template;
    }

    private final String id;
    private final String template;

    public String id() {
        return id;
    }

    public String format(Object... args) {
        return id + ": " + template.formatted(args);
    }
}
