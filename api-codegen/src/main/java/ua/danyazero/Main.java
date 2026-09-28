package ua.danyazero;

import java.io.IOException;
import java.nio.file.Path;

public class Main {
    static void main(String[] args) throws IOException {
        var root = Path.of(args[0]);
        boolean checkOnly = args.length > 1 && args[1].equals("--check");
        var writer = new SourceWriter(root, checkOnly);

        var elements = new ElementsReader().read();
        writer.write("ua.danyazero.obsession.api.elements", "StaticElements",
                ElementsCodegen.generateStatic(elements));
        writer.write("ua.danyazero.obsession.api.elements", "ReactiveElements",
                ElementsCodegen.generateReactive(elements));

        write(writer, EventsCodegen.generate(new EventsReader().read()));
        for (var declared : AttributesCodegen.generate(new AttributesReader().read())) {
            write(writer, declared);
        }

        for (var declared : KeywordsCodegen.generate(new KeywordsReader().read())) {
            write(writer, declared);
        }
        write(writer, CssCodegen.generate(new FunctionsReader().read()));
        write(writer, StylesCodegen.generate(new StylesReader().read()));
    }

    private static void write(SourceWriter writer, JavaClass declared) throws IOException {
        writer.write(declared.packageName(), declared.name(), declared.render());
    }
}
