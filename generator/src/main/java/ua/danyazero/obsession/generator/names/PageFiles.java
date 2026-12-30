package ua.danyazero.obsession.generator.names;

import java.util.List;
import java.util.regex.Pattern;

public record PageFiles(
        String bundle,
        String runtime,
        List<String> modules,
        String stylesheet
) {

    private static final Pattern FILE_PATTERN = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]*");

    public PageFiles {
        require("bundle", bundle);
        require("runtime", runtime);
        modules = List.copyOf(modules);
        if (stylesheet != null) require("stylesheet", stylesheet);
    }

    public boolean hasStylesheet() {
        return stylesheet != null;
    }

    private static void require(String part, String file) {
        if (file == null || !FILE_PATTERN.matcher(file).matches()) {
            throw new IllegalArgumentException("The " + part + " of a page is a file name without a path, but it is '" + file + "'");
        }
    }
}
