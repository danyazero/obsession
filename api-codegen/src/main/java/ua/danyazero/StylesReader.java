package ua.danyazero;

import tools.jackson.core.type.TypeReference;

import java.util.List;

class StylesReader extends Reader<List<StylesReader.Property>> {

    @Override
    String resourceName() {
        return "styles.yaml";
    }

    @Override
    TypeReference<List<Property>> typeReference() {
        return new TypeReference<>() {};
    }

    public record Property(
            String method,
            String property,
            String value,
            String separator,
            List<String> longhands,
            List<List<String>> forms
    ) { }

}
