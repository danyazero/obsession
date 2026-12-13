package ua.danyazero.obsession.runtime;

import java.io.IOException;

public interface PageShell {

    void render(PageResponse response, String assets, StateCodec codec, Dependencies dependencies) throws IOException;
}
