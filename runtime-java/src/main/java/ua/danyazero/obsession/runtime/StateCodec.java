package ua.danyazero.obsession.runtime;

import java.io.IOException;
import java.io.OutputStream;

@FunctionalInterface
public interface StateCodec {

    void write(Object value, OutputStream out) throws IOException;
}
