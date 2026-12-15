package ua.danyazero.obsession.spring;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(classes = TestApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "obsession.actions.path=/api/calls")
public class ActionPathTest {

    private final HttpClient client = HttpClient.newHttpClient();

    @LocalServerPort
    int port;

    @Test
    void endpoint_isAtThePathOfTheProperty() throws Exception {
        assertEquals(200, post("/api/calls/notes"));
        assertEquals(404, post("/_obsession/actions/notes"));
    }

    @Test
    void document_hasThePathOfTheProperty() throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/counter")).build();
        var body = client.send(request, HttpResponse.BodyHandlers.ofString()).body();

        assertTrue(body.contains("<meta name=\"o:actions\" content=\"/api/calls\">"), body);
    }

    private int post(String path) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"runs\":[{\"action\":\"add\",\"args\":{\"title\":\"Write\"}}]}"))
                .build();

        return client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
    }
}
