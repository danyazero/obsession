package ua.danyazero.obsession.spring;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(classes = TestApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public class PageRouteTest {

    private final HttpClient client = HttpClient.newHttpClient();

    @LocalServerPort
    int port;

    @Test
    void page_isRendered() throws Exception {
        var response = send(HttpRequest.newBuilder(uri("/counter")).GET());
        var body = response.body();

        assertEquals(200, response.statusCode());
        assertEquals("text/html;charset=UTF-8", response.headers().firstValue("Content-Type").orElseThrow());
        assertEquals("no-cache", response.headers().firstValue("Cache-Control").orElseThrow());
        assertEquals("chunked", response.headers().firstValue("Transfer-Encoding").orElseThrow());
        assertTrue(body.startsWith("<!DOCTYPE html><html lang=\"en\"><head>"), body);
        assertTrue(body.contains("<title>Counter</title>"), body);
        assertTrue(body.contains("<script type=\"module\" src=\"/_obsession/"), body);
        assertTrue(body.contains("<button o:id=\"0\">Count: 3</button>"), body);
        assertTrue(body.contains("<script type=\"application/json\" id=\"o:state\">{\"0\":{\"s\":{\"count\":3}}}</script>"), body);
    }

    @Test
    void listStateWithoutAValue_isRenderedAsAnEmptyList() throws Exception {
        var response = send(HttpRequest.newBuilder(uri("/tasks")).GET());
        var body = response.body();

        assertEquals(200, response.statusCode());
        assertTrue(body.contains("<span o:id=\"0\">0</span>"), body);
        assertTrue(body.contains("{\"0\":{\"s\":{\"tasks\":null}}}"), body);
    }

    @Test
    void page_acceptsGetOnly() throws Exception {
        var response = send(HttpRequest.newBuilder(uri("/counter")).POST(HttpRequest.BodyPublishers.noBody()));

        assertEquals(405, response.statusCode());
        assertEquals("GET", response.headers().firstValue("Allow").orElseThrow());
    }

    @Test
    void pathWithASlashAtTheEnd_isNotThePage() throws Exception {
        assertEquals(404, send(HttpRequest.newBuilder(uri("/counter/")).GET()).statusCode());
    }

    @Test
    void errorAfterTheHead_closesTheConnection() {
        assertThrows(IOException.class, () -> send(HttpRequest.newBuilder(uri("/broken")).GET()));
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }

    private HttpResponse<String> send(HttpRequest.Builder request) throws IOException, InterruptedException {
        return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }
}
