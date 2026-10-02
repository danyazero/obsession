package ua.danyazero;

import tools.jackson.core.type.TypeReference;

import java.util.List;

class ElementsReader extends Reader<List<ElementsReader.Element>> {

    @Override
    String resourceName() {
        return "elements.yaml";
    }

    @Override
    TypeReference<List<Element>> typeReference() {
        return new TypeReference<>() {};
    }

    public record Element(
            String tag,
            String kind,
            String attribute,
            String reactiveAttribute,
            String eventType
    ) { }

}
