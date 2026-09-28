package ua.danyazero;

import tools.jackson.core.type.TypeReference;

import java.util.List;
import java.util.Map;

class FunctionsReader extends Reader<FunctionsReader.Functions> {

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
            String method,
            String returns,
            String format,
            String pattern,
            String value,
            List<List<String>> forms
    ) { }

}
