package ua.danyazero.obsession.generator.names;

public record ClassName(
        String packageName,
        String simpleName
) {

    public static ClassName renderer(String component) {
        return generated(component, "$$Renderer");
    }

    public static ClassName actions(String component) {
        return generated(component, "$$Actions");
    }

    public static ClassName page(String page) {
        return generated(page, "$$Page");
    }

    public String qualifiedName() {
        return packageName.isEmpty() ? simpleName : packageName + "." + simpleName;
    }

    private static ClassName generated(String qualifiedName, String suffix) {
        var dot = qualifiedName.lastIndexOf('.');

        return new ClassName(dot < 0 ? "" : qualifiedName.substring(0, dot), qualifiedName.substring(dot + 1) + suffix);
    }
}
