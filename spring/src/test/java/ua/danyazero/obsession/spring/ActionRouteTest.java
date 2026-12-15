package ua.danyazero.obsession.spring;

import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationHandler;
import io.micrometer.observation.ObservationRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.web.filter.ServerHttpObservationFilter;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(classes = TestApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(ActionRouteTest.Observations.class)
public class ActionRouteTest {

    private static final String INCIDENT = "\"incident\":\"[0-9a-f-]{36}\"";

    private final HttpClient client = HttpClient.newHttpClient();

    @LocalServerPort
    int port;

    @BeforeEach
    void forgetErrors() {
        Observations.ERRORS.clear();
    }

    @Test
    void runs_giveTheirResults_andALaterRunReadsWhatAnEarlierOneWrote() throws Exception {
        var response = post("/_obsession/actions/notes", "application/json",
                "{\"runs\":[{\"action\":\"add\",\"args\":{\"title\":\"Write\"}},{\"action\":\"twice.2\",\"args\":{}}]}");

        assertEquals(200, response.statusCode());
        assertEquals("application/json", response.headers().firstValue("Content-Type").orElseThrow());
        assertEquals(String.valueOf(response.body().length()), response.headers().firstValue("Content-Length").orElseThrow());
        assertEquals("{\"results\":[{\"set\":{\"length\":5}},{\"value\":10}]}", response.body());
    }

    @Test
    void failedRun_givesTheError_andMarksTheObservation() throws Exception {
        var response = post("/_obsession/actions/notes", "application/json; charset=UTF-8",
                "{\"runs\":[{\"action\":\"add\",\"args\":{\"title\":\"Read\"}},{\"action\":\"fail.3\",\"args\":{}},{\"action\":\"twice.2\",\"args\":{}}]}");

        assertEquals(200, response.statusCode());
        assertTrue(Pattern.matches("\\{\"results\":\\[\\{\"set\":\\{\"length\":4}}],\"error\":\\{\"at\":1," + INCIDENT + ",\"message\":\"No more notes\","
                + "\"types\":\\[\"java.lang.IllegalStateException\",\"java.lang.RuntimeException\",\"java.lang.Exception\",\"java.lang.Throwable\"]}}",
                response.body()), response.body());

        var observed = Observations.ERRORS.poll(5, TimeUnit.SECONDS);
        assertNotNull(observed);
        assertEquals("No more notes", observed.getError().getMessage());
    }

    @Test
    void exceptionWithDetails_givesTheDetails_andDoesNotMarkTheObservation() throws Exception {
        var rejected = post("/_obsession/actions/notes", "application/json",
                "{\"runs\":[{\"action\":\"reject.4\",\"args\":{\"title\":\"Write\"}}]}");
        var failed = post("/_obsession/actions/notes", "application/json", "{\"runs\":[{\"action\":\"fail.3\",\"args\":{}}]}");

        assertEquals(200, rejected.statusCode());
        assertTrue(rejected.body().endsWith(",\"details\":\"Write\"}}"), rejected.body());
        assertEquals(200, failed.statusCode());
        assertEquals("No more notes", Observations.ERRORS.poll(5, TimeUnit.SECONDS).getError().getMessage());
        assertTrue(Observations.ERRORS.isEmpty());
    }

    @Test
    void unknownComponentOrAction_isNotFound() throws Exception {
        assertEquals(404, post("/_obsession/actions/other", "application/json", "{\"runs\":[{\"action\":\"add\",\"args\":{}}]}").statusCode());
        assertEquals(404, post("/_obsession/actions/notes", "application/json", "{\"runs\":[{\"action\":\"remove\",\"args\":{}}]}").statusCode());
    }

    @Test
    void invalidRequest_isABadRequest() throws Exception {
        assertEquals(400, post("/_obsession/actions/notes", "application/json", "{\"runs\":").statusCode());
        assertEquals(400, post("/_obsession/actions/notes", "application/json", "{\"runs\":[]}").statusCode());
        assertEquals(400, post("/_obsession/actions/notes", "application/json",
                "{\"runs\":[{\"action\":\"add\",\"args\":{\"title\":[1]}}]}").statusCode());
        assertEquals(400, post("/_obsession/actions/notes", "application/json",
                "{\"runs\":[{\"action\":\"add\",\"args\":{}}]}").statusCode());
    }

    @Test
    void contentThatIsNotJson_isUnsupported() throws Exception {
        assertEquals(415, post("/_obsession/actions/notes", "text/plain", "{\"runs\":[]}").statusCode());
        assertEquals(415, send(HttpRequest.newBuilder(uri("/_obsession/actions/notes"))
                .POST(HttpRequest.BodyPublishers.ofString("{\"runs\":[]}"))).statusCode());
    }

    @Test
    void requestFromAnotherOrigin_isForbidden() throws Exception {
        var body = "{\"runs\":[{\"action\":\"add\",\"args\":{\"title\":\"Write\"}}]}";

        assertEquals(403, send(json(body).header("Sec-Fetch-Site", "cross-site")).statusCode());
        assertEquals(403, send(json(body).header("Origin", "http://other.example.com")).statusCode());
        assertEquals(200, send(json(body).header("Sec-Fetch-Site", "same-origin")).statusCode());
        assertEquals(200, send(json(body).header("Origin", "http://localhost:" + port)).statusCode());
    }

    @Test
    void endpoint_acceptsPostOnly() throws Exception {
        var response = send(HttpRequest.newBuilder(uri("/_obsession/actions/notes")).GET());

        assertEquals(405, response.statusCode());
        assertEquals("POST", response.headers().firstValue("Allow").orElseThrow());
    }

    private HttpResponse<String> post(String path, String contentType, String body) throws IOException, InterruptedException {
        return send(HttpRequest.newBuilder(uri(path))
                .header("Content-Type", contentType)
                .POST(HttpRequest.BodyPublishers.ofString(body)));
    }

    private HttpRequest.Builder json(String body) {
        return HttpRequest.newBuilder(uri("/_obsession/actions/notes"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body));
    }

    private HttpResponse<String> send(HttpRequest.Builder request) throws IOException, InterruptedException {
        return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }

    @TestConfiguration
    static class Observations {

        static final BlockingQueue<Observation.Context> ERRORS = new LinkedBlockingQueue<>();

        @Bean
        ObservationRegistry observationRegistry() {
            var registry = ObservationRegistry.create();
            registry.observationConfig().observationHandler(new ObservationHandler<>() {
                @Override
                public boolean supportsContext(Observation.Context context) {
                    return true;
                }

                @Override
                public void onError(Observation.Context context) {
                    ERRORS.add(context);
                }
            });

            return registry;
        }

        @Bean
        ServerHttpObservationFilter observationFilter(ObservationRegistry registry) {
            return new ServerHttpObservationFilter(registry);
        }
    }
}
