package ua.danyazero;

import com.fasterxml.jackson.annotation.JsonProperty;
import tools.jackson.core.type.TypeReference;

import java.util.List;

class AttributesReader extends Reader<List<AttributesReader.Attribute>> {

    public static List<Attribute> read() {
        return new AttributesReader().readResource();
    }

    @Override
    String resourceName() {
        return "attributes.yaml";
    }

    @Override
    TypeReference<List<Attribute>> typeReference() {
        return new TypeReference<>() {};
    }

    public record Attribute(
            @JsonProperty(required = true) String method,
            @JsonProperty(required = true) String html,
            @JsonProperty(required = true) String js,
            String type,
            String attributeType,
            String kind,
            boolean varargs,
            List<String> on
    ) { }
    

}
