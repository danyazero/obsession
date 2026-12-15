package ua.danyazero.obsession.spring;

import org.springframework.http.HttpHeaders;
import org.springframework.web.servlet.function.ServerRequest;

import java.net.URI;
import java.net.URISyntaxException;

final class CrossOrigin {

    private static final String SEC_FETCH_SITE = "Sec-Fetch-Site";

    private CrossOrigin() { }

    static boolean isCrossOrigin(ServerRequest request) {
        var headers = request.headers();
        var site = headers.firstHeader(SEC_FETCH_SITE);
        if (site != null) {
            return !site.equals("same-origin") && !site.equals("none");
        }

        var origin = headers.firstHeader(HttpHeaders.ORIGIN);
        if (origin == null) {
            return false;
        }

        var host = headers.firstHeader(HttpHeaders.HOST);
        return host == null || !host.equalsIgnoreCase(authority(origin));
    }

    private static String authority(String origin) {
        try {
            var authority = new URI(origin).getRawAuthority();
            return authority == null ? "" : authority;
        } catch (URISyntaxException e) {
            return "";
        }
    }
}
