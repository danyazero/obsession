package ua.danyazero;

import java.io.IOException;
import java.nio.file.Path;

public class Main {
    static void main(String[] args) throws IOException {
        var root = Path.of(args[0]);
        boolean checkOnly = args.length > 1 && args[1].equals("--check");
        var writer = new SourceWriter(root, checkOnly);

        var problems = new Problems();

        var elements = new ElementsReader().read();
        var staticElements = ElementsCodegen.generateStatic(elements);
        var reactiveElements = ElementsCodegen.generateReactive(elements);

        var generatedEvents = EventsCodegen.generate(new EventsReader().read());
        var generatedAttributes = new AttributesCodegen(problems).generate(new AttributesReader().read());
        var generatedKeywords = KeywordsCodegen.generate(new KeywordsReader().read());
        var generatedFunctions = CssCodegen.generate(new FunctionsReader().read());

        var styles = new StylesReader().read();
        var longhands = new Longhands(styles, problems);
        failOnErrors(problems);

        var generatedStyles = StylesCodegen.generate(styles, longhands);
        problems.printTo(System.err);

        writer.write("ua.danyazero.obsession.api.elements", "StaticElements", staticElements);
        writer.write("ua.danyazero.obsession.api.elements", "ReactiveElements", reactiveElements);
        write(writer, generatedEvents);
        for (var attribute : generatedAttributes) { write(writer, attribute); }
        for (var keyword : generatedKeywords) { write(writer, keyword); }
        write(writer, generatedFunctions);
        write(writer, generatedStyles);
    }

    private static void failOnErrors(Problems problems) {
        if (!problems.hasErrors()) return;

        problems.printTo(System.err);
        System.exit(1);
    }

    private static void write(SourceWriter writer, JavaClass declared) throws IOException {
        writer.write(declared.packageName(), declared.name(), declared.render());
    }
}
