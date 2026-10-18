package ua.danyazero;

import com.fasterxml.jackson.annotation.JsonProperty;
import tools.jackson.core.type.TypeReference;

import java.util.List;

class ElementsReader extends Reader<List<ElementsReader.Element>> {

    public static List<Element> read() {
        return new ElementsReader().readResource();
    }

    @Override
    String resourceName() {
        return "elements.yaml";
    }

    @Override
    TypeReference<List<Element>> typeReference() {
        return new TypeReference<>() {};
    }

    public record Element(
            @JsonProperty(required = true) String tag,
            @JsonProperty(required = true) String kind,
            @JsonProperty(required = true) String attribute,
            @JsonProperty(required = true) String reactiveAttribute,
            String eventType
    ) { }

}
