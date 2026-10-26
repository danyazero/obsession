package ua.danyazero.obsession.processor;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;

import javax.annotation.processing.Processor;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.ToolProvider;

final class Compilation {

    private final DiagnosticCollector<JavaFileObject> diagnostics;

    private Compilation(DiagnosticCollector<JavaFileObject> diagnostics) {
        this.diagnostics = diagnostics;
    }

    static Compilation run(Processor processor, String... sources) {
        return run(processor, List.of(), sources);
    }

    static Compilation run(Processor processor, List<String> options, String... sources) {
        var files = new ArrayList<JavaFileObject>();
        for (int i = 0; i < sources.length; i++) files.add(source("S" + i, sources[i]));

        var compiler = ToolProvider.getSystemJavaCompiler();
        var collector = new DiagnosticCollector<JavaFileObject>();
        var task = compiler.getTask(null, null, collector, List.of("-proc:only"), null, files);
        task.setProcessors(List.of(processor));
        task.call();

        return new Compilation(collector);
    }

    List<String> errors() {
        return messages(Diagnostic.Kind.ERROR);
    }

    List<String> notes() {
        return messages(Diagnostic.Kind.NOTE);
    }

    private List<String> messages(Diagnostic.Kind kind) {
        return diagnostics.getDiagnostics().stream()
                .filter(it -> it.getKind() == kind)
                .map(it -> it.getMessage(null))
                .toList();
    }

    private static JavaFileObject source(String name, String code) {
        return new SimpleJavaFileObject(URI.create("string:///" + name + ".java"), JavaFileObject.Kind.SOURCE) {
            @Override
            public CharSequence getCharContent(boolean ignoreEncodingErrors) {
                return code;
            }
        };
    }

}