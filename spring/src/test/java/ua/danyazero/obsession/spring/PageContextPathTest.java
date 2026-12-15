package ua.danyazero.obsession.spring;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(classes = TestApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "server.servlet.context-path=/app")
class PageContextPathTest {

    @LocalServerPort
    int port;

    @Test
    void page_andItsFiles_areUnderTheContextPath() throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/app/counter")).build();
        var response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());

        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("<meta name=\"o:actions\" content=\"/app/_obsession/actions\">"), response.body());
        var script = Pattern.compile("<script type=\"module\" src=\"(/app/_obsession/[^\"]+)\"").matcher(response.body());
        assertTrue(script.find(), response.body());

        var bundle = HttpRequest.newBuilder(URI.create("http://localhost:" + port + script.group(1))).build();
        assertEquals(200, HttpClient.newHttpClient().send(bundle, HttpResponse.BodyHandlers.discarding()).statusCode());
    }
}
