package ua.danyazero.obsession.runtime;

import java.util.List;
import java.util.regex.Pattern;

public record PageEntry(
        String path,
        String page,
        String shell,
        String bundle,
        String runtime,
        List<String> modules,
        String stylesheet
) {

    private static final Pattern PATH = Pattern.compile("/[A-Za-z0-9._~/{}-]*");
    private static final Pattern CLASS = Pattern.compile("[\\p{L}_$][\\p{L}\\p{N}_$]*(\\.[\\p{L}_$][\\p{L}\\p{N}_$]*)*");
    private static final Pattern FILE_NAME = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]*");
    private static final Pattern MODULE = Pattern.compile("[a-z0-9-]+/[A-Za-z0-9_-][A-Za-z0-9._-]*\\.js");

    public PageEntry {
        require("path", path, PATH);
        require("page", page, CLASS);
        require("shell", shell, CLASS);
        require("bundle", bundle, FILE_NAME);
        require("runtime", runtime, FILE_NAME);
        for (var module : modules) require("module", module, MODULE);
        modules = List.copyOf(modules);
        if (stylesheet != null) require("stylesheet", stylesheet, FILE_NAME);
    }

    private static void require(String field, String value, Pattern pattern) {
        if (value == null || !pattern.matcher(value).matches()) {
            throw new IllegalArgumentException("the " + field + " '" + value + "' is not valid");
        }
    }
}
