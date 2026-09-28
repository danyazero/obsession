package ua.danyazero;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static java.nio.charset.StandardCharsets.UTF_8;

final class SourceWriter {

    private final Path root;
    private final boolean checkOnly;

    public SourceWriter(Path root, boolean checkOnly) {
        this.root = root;
        this.checkOnly = checkOnly;
    }

    public void write(String packageName, String className, String source) throws IOException {
        Path file = root.resolve(packageName.replace('.', '/')).resolve(className + ".java");
        String content = source.endsWith("\n") ? source : source + "\n";

        if (Files.exists(file) && Files.readString(file, UTF_8).equals(content)) return;
        if (checkOnly) return;

        Files.createDirectories(file.getParent());
        Files.writeString(file, content, UTF_8);
    }
}
