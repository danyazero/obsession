package ua.danyazero.obsession.blueprint;

public enum RefFacet {
    VALUE("value"),
    PENDING("pending"),
    ERROR("error"),
    INDEX("position"),
    FIRST("position"),
    LAST("position");

    private final String dependency;

    RefFacet(String dependency) {
        this.dependency = dependency;
    }

    public String dependency() {
        return dependency;
    }
}
