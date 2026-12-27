package ua.danyazero.obsession.runtime;

import java.io.IOException;

@FunctionalInterface
public interface PageRender {

    void render(PageResponse response, PageUrls urls, StateCodec codec, Dependencies dependencies) throws IOException;
}
