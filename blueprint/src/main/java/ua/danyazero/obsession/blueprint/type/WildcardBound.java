package ua.danyazero.obsession.blueprint.type;

public enum WildcardBound {
    EXTENDS("extends"),
    SUPER("super");

    private final String keyword;

    WildcardBound(String keyword) {
        this.keyword = keyword;
    }

    public String keyword() {
        return keyword;
    }
}
