package ua.danyazero.obsession.runtime;

import java.io.IOException;
import java.io.OutputStream;

public interface PageResponse {

    OutputStream body() throws IOException;

    void status(int status);
}
