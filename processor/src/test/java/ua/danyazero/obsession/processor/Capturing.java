package ua.danyazero.obsession.processor;

import javax.tools.*;
import java.util.Map;

final class Capturing extends ForwardingJavaFileManager<StandardJavaFileManager> {
    private final Map<String, Output> outputs;

    Capturing(StandardJavaFileManager delegate, Map<String, Output> outputs) {
        super(delegate);
        this.outputs = outputs;
    }

    @Override
    public FileObject getFileForOutput(JavaFileManager.Location location, String packageName,
                                       String relativeName, FileObject sibling) {
        return outputs.computeIfAbsent(relativeName, name -> new Output(name, JavaFileObject.Kind.OTHER));
    }

    @Override
    public JavaFileObject getJavaFileForOutput(JavaFileManager.Location location, String className,
                                               JavaFileObject.Kind kind, FileObject sibling) {
        return outputs.computeIfAbsent(className + kind.extension, name -> new Output(className.replace('.', '/') + kind.extension, kind));
    }
}
