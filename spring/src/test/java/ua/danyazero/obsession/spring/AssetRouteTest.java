package ua.danyazero.obsession.spring;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import ua.danyazero.obsession.runtime.PageIndex;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(classes = TestApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AssetRouteTest {

    private final HttpClient client = HttpClient.newHttpClient();

    @LocalServerPort
    int port;

    @Test
    void files_haveScripts_andAStylesheet() throws IOException {
        assertTrue(files().stream().anyMatch(it -> it.startsWith("runtime.")), files().toString());
        assertTrue(files().stream().anyMatch(it -> it.endsWith(".css")), files().toString());
    }

    @ParameterizedTest
    @MethodSource("files")
    void file_isServed_withItsType_andTheCacheHeader(String file) throws Exception {
        var response = send("GET", "/_obsession/" + file);

        assertEquals(200, response.statusCode());
        assertEquals(file.endsWith(".js") ? "text/javascript;charset=UTF-8" : "text/css;charset=UTF-8",
                response.headers().firstValue("Content-Type").orElseThrow());
        assertEquals("public, max-age=31536000, immutable", response.headers().firstValue("Cache-Control").orElseThrow());
        assertArrayEquals(resource("META-INF/obsession/" + file), response.body());
    }

    @ParameterizedTest
    @ValueSource(strings = { "pages", "unknown.js" })
    void otherName_isNotFound(String file) throws Exception {
        var response = send("GET", "/_obsession/" + file);

        assertEquals(404, response.statusCode());
        assertEquals(0, response.body().length);
    }

    @Test
    void file_acceptsGetOnly() throws Exception {
        var response = send("POST", "/_obsession/" + files().getFirst());

        assertEquals(405, response.statusCode());
        assertEquals("GET", response.headers().firstValue("Allow").orElseThrow());
    }

    static List<String> files() throws IOException {
        var index = new String(resource(PageIndex.FILE), StandardCharsets.UTF_8);

        return PageIndex.read("test", index).stream()
                .flatMap(it -> Stream.of(it.bundle(), it.runtime(), it.stylesheet()))
                .filter(Objects::nonNull)
                .distinct()
                .toList();
    }

    private static byte[] resource(String name) throws IOException {
        try (var in = AssetRouteTest.class.getClassLoader().getResourceAsStream(name)) {
            return Objects.requireNonNull(in, name).readAllBytes();
        }
    }

    private HttpResponse<byte[]> send(String method, String path) throws IOException, InterruptedException {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .method(method, HttpRequest.BodyPublishers.noBody())
                .build();

        return client.send(request, HttpResponse.BodyHandlers.ofByteArray());
    }
}
