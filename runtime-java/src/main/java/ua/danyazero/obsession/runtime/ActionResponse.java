package ua.danyazero.obsession.runtime;

import ua.danyazero.obsession.api.action.ErrorDetails;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public record ActionResponse(List<RunResult> results, Failure failure) {

    private static final System.Logger LOGGER = System.getLogger(ActionResponse.class.getName());

    public ActionResponse {
        results = List.copyOf(results);
    }

    public record Failure(UUID incident, Throwable exception) {

        public Failure {
            Objects.requireNonNull(incident, "incident");
            Objects.requireNonNull(exception, "exception");
        }
    }

    public byte[] json(StateCodec codec) throws IOException {
        var response = new LinkedHashMap<String, Object>();
        response.put("results", results.stream().map(ActionResponse::result).toList());
        if (failure == null) {
            return encode(response, codec);
        }

        var exception = failure.exception();
        var error = new LinkedHashMap<String, Object>();
        error.put("at", results.size());
        error.put("incident", failure.incident().toString());
        error.put("message", exception.getMessage());
        error.put("types", FailureRecord.types(exception));
        response.put("error", error);
        if (!(exception instanceof ErrorDetails<?> source)) {
            return encode(response, codec);
        }

        try {
            error.put("details", source.details());
            return encode(response, codec);
        } catch (IOException | RuntimeException e) {
            error.remove("details");
            try {
                var bytes = encode(response, codec);
                LOGGER.log(System.Logger.Level.WARNING, "The response has no details of the error, because they cannot be written", e);
                return bytes;
            } catch (IOException | RuntimeException again) {
                again.addSuppressed(e);
                throw again;
            }
        }
    }

    private static Map<String, Object> result(RunResult result) {
        return switch (result) {
            case RunResult.None ignored -> Map.of();
            case RunResult.Value(var value) -> Collections.singletonMap("value", value);
            case RunResult.Written(var key, var value) -> Map.of("set", Collections.singletonMap(key, value));
        };
    }

    private static byte[] encode(Object value, StateCodec codec) throws IOException {
        var bytes = new ByteArrayOutputStream();
        codec.write(value, bytes);

        return bytes.toByteArray();
    }
}
