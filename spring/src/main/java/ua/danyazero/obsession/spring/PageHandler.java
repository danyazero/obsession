package ua.danyazero.obsession.spring;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.function.HandlerFunction;
import org.springframework.web.servlet.function.ServerRequest;
import org.springframework.web.servlet.function.ServerResponse;
import ua.danyazero.obsession.runtime.Dependencies;
import ua.danyazero.obsession.runtime.PageResponse;
import ua.danyazero.obsession.runtime.PageShell;
import ua.danyazero.obsession.runtime.PageUrls;
import ua.danyazero.obsession.runtime.StateCodec;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

final class PageHandler implements HandlerFunction<ServerResponse> {

    static final String ASSETS = "/_obsession/";

    private static final MediaType HTML = new MediaType(MediaType.TEXT_HTML, StandardCharsets.UTF_8);

    private final PageShell shell;
    private final StateCodec codec;
    private final Dependencies dependencies;
    private final String actions;

    PageHandler(PageShell shell, StateCodec codec, Dependencies dependencies, String actions) {
        this.shell = shell;
        this.codec = codec;
        this.dependencies = dependencies;
        this.actions = actions;
    }

    @Override
    public ServerResponse handle(ServerRequest request) {
        var contextPath = request.requestPath().contextPath().value();
        var urls = new PageUrls(contextPath + ASSETS, contextPath + actions);

        return ServerResponse.ok()
                .contentType(HTML)
                .cacheControl(CacheControl.noCache())
                .build((req, res) -> {
                    shell.render(new ServletPageResponse(res), urls, codec, dependencies);
                    return null;
                });
    }

    static ServerResponse notAllowed(ServerRequest req) {
        return ServerResponse
                .status(HttpStatus.METHOD_NOT_ALLOWED)
                .header(HttpHeaders.ALLOW, "GET")
                .build();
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
