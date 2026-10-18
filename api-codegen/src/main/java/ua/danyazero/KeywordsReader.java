package ua.danyazero;

import com.fasterxml.jackson.annotation.JsonProperty;
import tools.jackson.core.type.TypeReference;

import java.util.List;
import java.util.Map;

class KeywordsReader extends Reader<KeywordsReader.Keywords> {

    public static Keywords read() {
        return new KeywordsReader().readResource();
    }

    @Override
    String resourceName() {
        return "style-keywords.yaml";
    }

    @Override
    TypeReference<Keywords> typeReference() {
        return new TypeReference<>() {};
    }

    public record Keywords(
            Map<String, List<String>> sets,
            List<Keyword> keywords
    ) { }

    public record Keyword(
            @JsonProperty(required = true) String name,
            List<String> interfaces,
            List<String> values,
            List<String> include,
            Map<String, String> css
    ) { }

}
