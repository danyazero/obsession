package ua.danyazero;

import tools.jackson.core.type.TypeReference;

import java.util.List;

class AttributesReader extends Reader<List<AttributesReader.Attribute>> {

    @Override
    String resourceName() {
        return "attributes.yaml";
    }

    @Override
    TypeReference<List<Attribute>> typeReference() {
        return new TypeReference<>() {};
    }

    public record Attribute(
            String  method,
            String html,
            String js,
            String type,
            String attributeType,
            String role,
            Boolean presence,
            List<String> on
    ) { }
    

}
