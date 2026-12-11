package ua.danyazero.obsession.runtime;

import java.io.IOException;
import java.io.OutputStream;

public interface PageShell {

    void render(OutputStream out, String assets, StateCodec codec, Dependencies dependencies) throws IOException;
}
