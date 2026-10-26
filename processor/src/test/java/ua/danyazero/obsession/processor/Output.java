package ua.danyazero.obsession.processor;

import javax.tools.SimpleJavaFileObject;
import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;

final class Output extends SimpleJavaFileObject {
    private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();

    Output(String name, Kind kind) {
        super(URI.create("mem:///" + name), kind);
    }

    @Override
    public OutputStream openOutputStream() {
        return bytes;
    }

    @Override
    public CharSequence getCharContent(boolean ignoreEncodingErrors) {
        return text();
    }

    String text() {
        return bytes.toString(StandardCharsets.UTF_8);
    }
}
