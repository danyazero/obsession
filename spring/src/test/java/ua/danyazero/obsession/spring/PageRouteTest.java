package ua.danyazero.obsession.spring;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.regex.Pattern;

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
        assertTrue(body.contains("<meta name=\"o:actions\" content=\"/_obsession/actions\"><link rel=\"modulepreload\""), body);
        assertTrue(body.contains("<script type=\"module\" src=\"/_obsession/"), body);
        assertTrue(body.contains("<button o:id=\"0\">Count: 3</button>"), body);
        assertTrue(body.contains("<script type=\"application/json\" id=\"o:state\">{\"0\":{\"s\":{\"count\":3}}}</script>"), body);
    }

    @Test
    void valueOfAFunctionWithAJavaBody_isInTheHtml() throws Exception {
        var body = send(HttpRequest.newBuilder(uri("/draft")).GET()).body();

        assertTrue(body.matches("(?s).*<button o:id=\"\\d\" disabled(=\"\")?>Save</button>.*"), body);
    }

    @Test
    void listStateWithoutAValue_isNull() throws Exception {
        var response = send(HttpRequest.newBuilder(uri("/tasks")).GET());
        var body = response.body();

        assertEquals(200, response.statusCode());
        assertTrue(body.contains("<span o:id=\"0\">No list</span>"), body);
        assertTrue(body.contains("{\"0\":{\"s\":{\"tasks\":null}}}"), body);
    }

    @Test
    void pageWithParams_isMadeWithTheParamsOfItsUrl_andKeepsThemForTheBrowser() throws Exception {
        var response = send(HttpRequest.newBuilder(uri("/items/42?sort=name")).GET());
        var body = response.body();

        assertEquals(200, response.statusCode());
        assertTrue(body.contains("<span o:id=\"0\">Item 42 by name in all</span>"), body);
        assertTrue(body.contains("<script type=\"application/json\" id=\"o:state\">{\"0\":{\"p\":{\"id\":42,\"sort\":\"name\",\"tab\":null}}}</script>"), body);
    }

    @Test
    void notRequiredParam_thatTheQueryHas_isGivenToThePage() throws Exception {
        var response = send(HttpRequest.newBuilder(uri("/items/42?tab=done&sort=name")).GET());
        var body = response.body();

        assertEquals(200, response.statusCode());
        assertTrue(body.contains("<span o:id=\"0\">Item 42 by name in done</span>"), body);
        assertTrue(body.contains("{\"0\":{\"p\":{\"id\":42,\"sort\":\"name\",\"tab\":\"done\"}}}"), body);
    }

    @Test
    void pageWithAParamThatIsNotValid_orMissing_isNotFound() throws Exception {
        for (var path : List.of("/items/x?sort=name", "/items/042?sort=name", "/items/42", "/items/42?sort=a&sort=b", "/items/42?sort=name&tab=a&tab=b")) {
            var response = send(HttpRequest.newBuilder(uri(path)).GET());

            assertEquals(404, response.statusCode(), path);
            assertFalse(response.body().contains("o:state"), path);
        }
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
    void errorAfterTheHead_endsTheDocument_withTheFailureRecordAndTheErrorPage_inPlaceOfTheRootAndTheState() throws Exception {
        var response = send(HttpRequest.newBuilder(uri("/broken")).GET());
        var body = response.body();

        assertEquals(200, response.statusCode());
        var failure = Pattern.compile("<body><!--\\$\\w+ id=0 ref=0--><!--/-->"
                + "<script type=\"application/json\" id=\"o:failure\">\\{\"id\":\"([0-9a-f-]+)\","
                + "\"types\":\\[\"java.lang.ArithmeticException\",\"java.lang.RuntimeException\",\"java.lang.Exception\",\"java.lang.Throwable\"]}</script>"
                + "<template id=\"o:failure-page\">.*<code>([0-9a-f-]+)</code>.*</template>"
                + "<script type=\"module\" src=\"/_obsession/[^\"]+\"></script></body></html>").matcher(body);
        assertTrue(failure.find(), body);
        assertEquals(failure.group(1), failure.group(2));
        assertFalse(body.contains("o:state"), body);
    }

    @Test
    void checkedExceptionOfALoaderInAChild_closesTheMarkupThatWasOpen_atTheLastCompleteBoundary() throws Exception {
        var response = send(HttpRequest.newBuilder(uri("/unavailable")).GET());
        var body = response.body();

        assertEquals(200, response.statusCode());
        assertTrue(Pattern.compile("<body><!--\\$\\w+ id=0--><div><h1>Tasks</h1><section>"
                + "<!--\\$\\w+ id=0 ref=0--><span o:id=\"0\">2</span><!--/-->"
                + "</section></div><!--/-->"
                + "<script type=\"application/json\" id=\"o:failure\">\\{\"id\":\"[0-9a-f-]+\","
                + "\"types\":\\[\"java.io.FileNotFoundException\",\"java.io.IOException\",").matcher(body).find(), body);
        assertTrue(body.endsWith("</script></body></html>"), body);
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }

    private HttpResponse<String> send(HttpRequest.Builder request) throws IOException, InterruptedException {
        return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }
}
