package ua.danyazero.obsession.generator.js;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Properties;
import java.util.regex.Pattern;

public record RuntimeManifest(
        String file,
        List<String> exports
) {

    private static final Pattern FILE_PATTERN = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]*\\.js");
    private static final Pattern NAME_PATTERN = Pattern.compile("[A-Za-z][A-Za-z0-9]*");

    public RuntimeManifest {
        exports = List.copyOf(exports);

        if (file == null || !FILE_PATTERN.matcher(file).matches()) {
            throw new IllegalArgumentException("The runtime is a .js file without a path, but it is '" + file + "'");
        }

        var names = new HashSet<String>();
        for (var export : exports) {
            if (!NAME_PATTERN.matcher(export).matches()) {
                throw new IllegalArgumentException("The runtime exports a name that is not a plain identifier: '" + export + "'");
            }
            if (!names.add(export)) {
                throw new IllegalArgumentException("The runtime exports '" + export + "' more than one time");
            }
        }
    }

    public static RuntimeManifest from(Properties properties) {
        var file = properties.getProperty("file");
        var exports = properties.getProperty("exports");
        if (exports == null) {
            throw new IllegalArgumentException("The runtime manifest has no 'exports'");
        }

        return new RuntimeManifest(file, exports.isBlank() ? List.of() : List.of(exports.split(",", -1)));
    }

    public boolean exports(String name) {
        return exports.contains(name);
    }
}
