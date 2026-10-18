package ua.danyazero;

import com.fasterxml.jackson.annotation.JsonProperty;
import tools.jackson.core.type.TypeReference;

import java.util.List;

class StylesReader extends Reader<List<StylesReader.Property>> {

    public static List<Property> read() {
        return new StylesReader().readResource();
    }

    @Override
    String resourceName() {
        return "styles.yaml";
    }

    @Override
    TypeReference<List<Property>> typeReference() {
        return new TypeReference<>() {};
    }

    public record Property(
            @JsonProperty(required = true) String method,
            @JsonProperty(required = true) String property,
            String value,
            String separator,
            List<String> longhands,
            List<List<String>> forms
    ) { }

}
