package ua.danyazero.obsession.spring;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.servlet.function.ServerRequest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class CrossOriginTest {

    @Test
    void fetchMetadata_allowsTheSameOriginOnly() {
        assertFalse(CrossOrigin.isCrossOrigin(request("Sec-Fetch-Site", "same-origin")));
        assertFalse(CrossOrigin.isCrossOrigin(request("Sec-Fetch-Site", "none")));
        assertTrue(CrossOrigin.isCrossOrigin(request("Sec-Fetch-Site", "same-site")));
        assertTrue(CrossOrigin.isCrossOrigin(request("Sec-Fetch-Site", "cross-site")));
    }

    @Test
    void fetchMetadata_isReadBeforeTheOrigin() {
        assertTrue(CrossOrigin.isCrossOrigin(request("Sec-Fetch-Site", "cross-site", "Origin", "https://app.example.com")));
        assertFalse(CrossOrigin.isCrossOrigin(request("Sec-Fetch-Site", "same-origin", "Origin", "https://other.example.com")));
    }

    @Test
    void originWithoutFetchMetadata_isTheHostOfTheRequest() {
        assertFalse(CrossOrigin.isCrossOrigin(request("Origin", "https://app.example.com")));
        assertFalse(CrossOrigin.isCrossOrigin(request("Origin", "https://APP.example.com")));
        assertTrue(CrossOrigin.isCrossOrigin(request("Origin", "https://api.example.com")));
        assertTrue(CrossOrigin.isCrossOrigin(request("Origin", "https://app.example.com:8443")));
        assertTrue(CrossOrigin.isCrossOrigin(request("Origin", "null")));
        assertTrue(CrossOrigin.isCrossOrigin(request("Origin", "not a url")));
    }

    @Test
    void requestWithoutFetchMetadataAndOrigin_isNotFromABrowser_andIsAllowed() {
        assertFalse(CrossOrigin.isCrossOrigin(request()));
    }

    private static ServerRequest request(String... headers) {
        var servlet = new MockHttpServletRequest("POST", "/_obsession/actions/notes");
        servlet.addHeader("Host", "app.example.com");
        for (int i = 0; i < headers.length; i += 2) {
            servlet.addHeader(headers[i], headers[i + 1]);
        }

        return ServerRequest.create(servlet, List.of());
    }
}
