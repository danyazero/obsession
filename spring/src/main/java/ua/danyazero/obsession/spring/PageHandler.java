package ua.danyazero.obsession.spring;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.function.HandlerFunction;
import org.springframework.web.servlet.function.ServerRequest;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.function.ServerResponse;
import ua.danyazero.obsession.runtime.Dependencies;
import ua.danyazero.obsession.runtime.PageParamException;
import ua.danyazero.obsession.runtime.PageRender;
import ua.danyazero.obsession.runtime.PageRequest;
import ua.danyazero.obsession.runtime.PageResponse;
import ua.danyazero.obsession.runtime.PageShell;
import ua.danyazero.obsession.runtime.PageUrls;
import ua.danyazero.obsession.runtime.StateCodec;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

final class PageHandler implements HandlerFunction<ServerResponse> {

    private static final MediaType HTML = new MediaType(MediaType.TEXT_HTML, StandardCharsets.UTF_8);

    private final PageShell shell;
    private final StateCodec codec;
    private final Dependencies dependencies;
    private final String assets;
    private final String actions;

    PageHandler(PageShell shell, StateCodec codec, Dependencies dependencies, String assets, String actions) {
        this.shell = shell;
        this.codec = codec;
        this.dependencies = dependencies;
        this.assets = assets;
        this.actions = actions;
    }

    @Override
    public ServerResponse handle(ServerRequest request) {
        var page = create(request);
        var contextPath = request.requestPath().contextPath().value();
        var urls = new PageUrls(contextPath + assets, contextPath + actions);

        return ServerResponse.ok()
                .contentType(HTML)
                .cacheControl(CacheControl.noCache())
                .build((req, res) -> {
                    page.render(new ServletPageResponse(res), urls, codec, dependencies);
                    return null;
                });
    }

    private PageRender create(ServerRequest request) {
        try {
            return shell.create(new ServerPageRequest(request));
        } catch (PageParamException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, null, e);
        }
    }

    static ServerResponse notAllowed(ServerRequest req) {
        return ServerResponse
                .status(HttpStatus.METHOD_NOT_ALLOWED)
                .header(HttpHeaders.ALLOW, "GET")
                .build();
    }

    private record ServerPageRequest(ServerRequest request) implements PageRequest {

        @Override
        public String path(String name) {
            return request.pathVariables().get(name);
        }

        @Override
        public List<String> query(String name) {
            return request.params().getOrDefault(name, List.of());
        }
    }

    private record ServletPageResponse(HttpServletResponse servlet) implements PageResponse {

        @Override
        public OutputStream body() throws IOException {
            return servlet.getOutputStream();
        }

        @Override
        public void status(int status) {
            servlet.setStatus(status);
        }
    }
}
