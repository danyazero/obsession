package ua.danyazero.obsession.spring;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.web.servlet.function.HandlerFunction;
import org.springframework.web.servlet.function.ServerRequest;
import org.springframework.web.servlet.function.ServerResponse;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;

public class AssetHandler implements HandlerFunction<ServerResponse> {
    private static final String DIRECTORY = "META-INF/obsession/";
    private static final String MODULES = "js/";
    private static final String CACHE = "public, max-age=31536000, immutable";
    private static final Map<String, MediaType> TYPES = Map.of(
            ".js", new MediaType("text", "javascript", StandardCharsets.UTF_8),
            ".css", new MediaType("text", "css", StandardCharsets.UTF_8)
    );

    private final String version;
    private final Map<String, Asset> assets;

    private AssetHandler(String version, Map<String, Asset> assets) {
        this.version = version;
        this.assets = Map.copyOf(assets);
    }

    @Override
    public ServerResponse handle(ServerRequest request) throws Exception {
        var asset = assets.get(request.pathVariable("file").substring(1));
        if (asset == null) return ServerResponse.notFound().build();

        var cache = request.pathVariable("version").equals(version) ? CACHE : "no-cache";

        return ServerResponse.ok()
                .contentType(asset.type())
                .contentLength(asset.data().length)
                .header(HttpHeaders.CACHE_CONTROL, cache)
                .build((req, res) -> {
                    res.getOutputStream().write(asset.data());
                    return null;
                });
    }

    static AssetHandler load(ClassLoader loader, List<Page> pages, ModuleFiles modules) throws IOException {
        var assets = new HashMap<String, Asset>();
        for (var entry : modules.contents().entrySet()) {
            var asset = new Asset(moduleType(entry.getKey()), entry.getValue());
            assets.put(MODULES + entry.getKey(), asset);
        }
        for (var page : pages) {
            var entry = page.entry();
            var files = Stream.of(entry.bundle(), entry.runtime(), entry.stylesheet())
                    .filter(Objects::nonNull)
                    .toList();

            for (var module : entry.modules()) {
                if (!modules.contents().containsKey(module)) {
                    throw new IllegalStateException("The JavaScript module '" + module + "' of the page '" + entry.page() + "' is not in "
                                                    + ModuleFiles.DIRECTORY + ". Add the file to the resources of the application, or add the library that has it.");
                }
            }

            for (var file : files) {
                if (assets.containsKey(file)) continue;

                var type = TYPES.get(extensionOf(file));
                if (type == null) {
                    throw new IllegalStateException("The file '" + file + "' of the page '" + entry.page() + "' has an unknown type. A page file ends with .js or .css.");
                }
                assets.put(file, new Asset(type, read(loader, file, entry.page())));
            }
        }

        return new AssetHandler(modules.version(), assets);
    }

    private static MediaType moduleType(String file) {
        var type = TYPES.get(extensionOf(file));

        return type != null ? type : MediaTypeFactory.getMediaType(file).orElse(MediaType.APPLICATION_OCTET_STREAM);
    }

    private static String extensionOf(String file) {
        return file.substring(Math.max(file.lastIndexOf('.'), 0));
    }

    private static byte[] read(ClassLoader loader, String file, String page) throws IOException {
        try (var in = loader.getResourceAsStream(DIRECTORY + file)) {
            if (in == null) {
                throw new IllegalStateException("The file '" + file + "' of the page '" + page + "' is not in "
                                                + DIRECTORY + ". Build the module of the page again.");
            }

            return in.readAllBytes();
        }
    }
}
