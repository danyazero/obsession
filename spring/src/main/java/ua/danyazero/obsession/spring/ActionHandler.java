package ua.danyazero.obsession.spring;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.filter.ServerHttpObservationFilter;
import org.springframework.web.servlet.function.HandlerFunction;
import org.springframework.web.servlet.function.ServerRequest;
import org.springframework.web.servlet.function.ServerResponse;
import ua.danyazero.obsession.api.action.ErrorDetails;
import ua.danyazero.obsession.runtime.ActionDispatcher;
import ua.danyazero.obsession.runtime.ActionNotFoundException;
import ua.danyazero.obsession.runtime.ActionResponse;
import ua.danyazero.obsession.runtime.Dependencies;
import ua.danyazero.obsession.runtime.InvalidRequestException;
import ua.danyazero.obsession.runtime.StateCodec;

import java.io.IOException;

final class ActionHandler implements HandlerFunction<ServerResponse> {

    private static final System.Logger LOGGER = System.getLogger(ActionHandler.class.getName());

    private final StateCodec codec;
    private final ActionDispatcher dispatcher;
    private final Dependencies dependencies;

    ActionHandler(StateCodec codec, ActionDispatcher dispatcher, Dependencies dependencies) {
        this.codec = codec;
        this.dispatcher = dispatcher;
        this.dependencies = dependencies;
    }

    @Override
    public ServerResponse handle(ServerRequest request) throws IOException {
        if (CrossOrigin.isCrossOrigin(request)) {
            LOGGER.log(System.Logger.Level.DEBUG, "The action request " + request.path() + " comes from another origin");
            return ServerResponse.status(HttpStatus.FORBIDDEN).build();
        }

        var contentType = request.headers().contentType();
        if (contentType.isEmpty() || !MediaType.APPLICATION_JSON.equalsTypeAndSubtype(contentType.get())) {
            return ServerResponse.status(HttpStatus.UNSUPPORTED_MEDIA_TYPE).build();
        }

        try {
            var actions = codec.read(request.servletRequest().getInputStream());
            var response = dispatcher.dispatch(request.pathVariable("hash"), actions, dependencies);
            if (response.failure() instanceof ActionResponse.Failure(var ignored, var exception) && !(exception instanceof ErrorDetails<?>)) {
                ServerHttpObservationFilter.recordHandledException(request.servletRequest(), exception);
            }

            return ServerResponse.ok()
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(response.json(codec));
        } catch (InvalidRequestException e) {
            LOGGER.log(System.Logger.Level.DEBUG, "The action request " + request.path() + " is not valid: " + e.getMessage());
            return ServerResponse.badRequest().build();
        } catch (ActionNotFoundException e) {
            LOGGER.log(System.Logger.Level.DEBUG, "The action request " + request.path() + " has no action: " + e.getMessage());
            return ServerResponse.notFound().build();
        }
    }

    static ServerResponse notAllowed(ServerRequest request) {
        return ServerResponse
                .status(HttpStatus.METHOD_NOT_ALLOWED)
                .header(HttpHeaders.ALLOW, "POST")
                .build();
    }
}
