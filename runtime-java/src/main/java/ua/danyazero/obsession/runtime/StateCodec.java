package ua.danyazero.obsession.runtime;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

public interface StateCodec {

    void write(Object value, OutputStream out) throws IOException;

    ActionRequest read(InputStream in) throws IOException;
}
