package ua.danyazero.obsession.processor;

import java.net.URI;
import java.util.*;

import javax.annotation.processing.Processor;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.ToolProvider;

final class Compilation {

    private final DiagnosticCollector<JavaFileObject> diagnostics;
    private final Map<String, Output> outputs;

    private Compilation(DiagnosticCollector<JavaFileObject> diagnostics, Map<String, Output> outputs) {
        this.diagnostics = diagnostics;
        this.outputs = outputs;
    }

    static Compilation run(Processor processor, String... sources) {
        return run(processor, List.of(), sources);
    }

    static Compilation runAndCompile(Processor processor, Map<String, String> sources) {
        return start(processor, List.of("-proc:full"), sources.entrySet().stream()
                .map(it -> source(it.getKey(), it.getValue()))
                .toList());
    }

    static Compilation run(Processor processor, List<String> options, String... sources) {
        var arguments = new ArrayList<>(List.of("-proc:only"));
        arguments.addAll(options);

        var files = new ArrayList<JavaFileObject>();
        for (int i = 0; i < sources.length; i++) files.add(source("S" + i, sources[i]));

        return start(processor, arguments, files);
    }

    private static Compilation start(Processor processor, List<String> arguments, List<JavaFileObject> files) {
        var compiler = ToolProvider.getSystemJavaCompiler();
        var collector = new DiagnosticCollector<JavaFileObject>();
        var outputs = new HashMap<String, Output>();
        var manager = new Capturing(compiler.getStandardFileManager(null, null, null), outputs);

        var task = compiler.getTask(null, manager, collector, arguments, null, files);
        task.setProcessors(List.of(processor));
        task.call();

        return new Compilation(collector, outputs);
    }

    Optional<String> resource(String path) {
        return Optional.ofNullable(outputs.get(path)).map(Output::text);
    }

    Optional<String> generatedSource(String className) {
        return Optional.ofNullable(outputs.get(className + ".java")).map(Output::text);
    }

    List<String> errors() {
        return messages(Diagnostic.Kind.ERROR);
    }

    List<String> notes() {
        return messages(Diagnostic.Kind.NOTE);
    }

    List<String> warnings() {
        return messages(Diagnostic.Kind.WARNING);
    }

    Set<String> files() {
        return Set.copyOf(outputs.keySet());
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