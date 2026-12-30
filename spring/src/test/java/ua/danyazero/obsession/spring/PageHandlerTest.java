package ua.danyazero.obsession.spring;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.function.RouterFunctions;
import org.springframework.web.servlet.function.ServerRequest;
import ua.danyazero.obsession.runtime.PageParamException;
import ua.danyazero.obsession.runtime.PageParams;
import ua.danyazero.obsession.runtime.PageShell;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class PageHandlerTest {

    @Test
    void shell_readsThePathParamsOfTheRoute_andTheParamsOfTheQuery() {
        var read = new ArrayList<Object>();
        PageShell shell = request -> {
            read.add(PageParams.path(request, "id", PageParams::asLong));
            read.add(PageParams.query(request, "tag", PageParams::asString));
            read.add(PageParams.optionalQuery(request, "page", PageParams::asInt));
            return (response, urls, codec, dependencies) -> { };
        };

        handler(shell).handle(request("42", Map.of("tag", "new")));

        assertEquals(Arrays.asList(42L, "new", null), read);
    }

    @Test
    void paramThatIsNotValid_isNotFound_beforeTheResponseStarts() {
        var invalid = new PageParamException("The value of the page parameter 'id' is not valid");
        PageShell shell = request -> {
            throw invalid;
        };

        var failure = assertThrows(ResponseStatusException.class, () -> handler(shell).handle(request("x", Map.of())));

        assertEquals(HttpStatus.NOT_FOUND, failure.getStatusCode());
        assertSame(invalid, failure.getCause());
    }

    @Test
    void otherFailureOfTheShell_isNotTurnedIntoNotFound() {
        var broken = new IllegalStateException("The route of the page has no path parameter 'slug'");
        PageShell shell = request -> {
            throw broken;
        };

        assertSame(broken, assertThrows(IllegalStateException.class, () -> handler(shell).handle(request("42", Map.of()))));
    }

    private static PageHandler handler(PageShell shell) {
        return new PageHandler(shell, null, null, "/_obsession/e3b0c442/", "/_obsession/actions");
    }

    private static ServerRequest request(String id, Map<String, String> query) {
        var servlet = new MockHttpServletRequest("GET", "/tasks/" + id);
        query.forEach(servlet::addParameter);
        servlet.setAttribute(RouterFunctions.URI_TEMPLATE_VARIABLES_ATTRIBUTE, Map.of("id", id));

        return ServerRequest.create(servlet, List.of());
    }
}
