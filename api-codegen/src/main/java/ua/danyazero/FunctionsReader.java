package ua.danyazero;

import com.fasterxml.jackson.annotation.JsonProperty;
import tools.jackson.core.type.TypeReference;

import java.util.List;
import java.util.Map;

class FunctionsReader extends Reader<FunctionsReader.Functions> {

    public static Functions read() {
        return new FunctionsReader().readResource();
    }

    @Override
    String resourceName() {
        return "style-functions.yaml";
    }

    @Override
    TypeReference<Functions> typeReference() {
        return new TypeReference<>() {};
    }

    public record Functions(
            Map<String, String> patterns,
            List<Function> functions
    ) { }

    public record Function(
            @JsonProperty(required = true) String method,
            @JsonProperty(required = true) String returns,
            @JsonProperty(required = true) String format,
            String pattern,
            String value,
            List<List<String>> forms
    ) { }

}
