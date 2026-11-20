package ua.danyazero.obsession.generator.js;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

public record RuntimeManifest(
        String file,
        List<Export> exports
) {

    private static final Pattern FILE_PATTERN = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]*\\.js");
    private static final Pattern NAME_PATTERN = Pattern.compile("[A-Za-z][A-Za-z0-9]*");
    private static final Pattern ALIAS_PATTERN = Pattern.compile("_[A-Za-z0-9]+");

    public record Export(String name, String alias) { }

    public RuntimeManifest {
        exports = List.copyOf(exports);

        if (file == null || !FILE_PATTERN.matcher(file).matches()) {
            throw new IllegalArgumentException("The runtime is a .js file without a path, but it is '" + file + "'");
        }

        var names = new HashSet<String>();
        var aliases = new HashSet<String>();
        for (var export : exports) {
            if (!NAME_PATTERN.matcher(export.name()).matches()) {
                throw new IllegalArgumentException("The runtime exports a name that is not a plain identifier: '" + export.name() + "'");
            }
            if (!ALIAS_PATTERN.matcher(export.alias()).matches()) {
                throw new IllegalArgumentException("The alias of '" + export.name() + "' must start with '_', but it is '" +export.alias() + "'");
            }

            if (!names.add(export.name())) {
                throw new IllegalArgumentException("The runtime exports '" + export.name() + "' more than one time");
            }
            if (!aliases.add(export.alias())) {
                throw new IllegalArgumentException("More than one export has the same alias '" + export.alias() + "'");
            }
        }
    }

    public Optional<Export> export(String name) {
        return exports.stream()
                .filter(it -> it.name.equals(name))
                .findFirst();
    }
}
