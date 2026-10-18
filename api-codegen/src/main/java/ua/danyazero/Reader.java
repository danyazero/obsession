package ua.danyazero;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.dataformat.yaml.YAMLFactory;

abstract class Reader<T> {
    private final ObjectMapper mapper = new ObjectMapper(new YAMLFactory());

    abstract String resourceName();

    abstract TypeReference<T> typeReference();

    T readResource() {
        try (var input = this.getClass().getClassLoader().getResourceAsStream(this.resourceName())) {
            return mapper.readValue(input, typeReference());
        } catch (Exception e) {
            throw new IllegalStateException(resourceName() + ": " + e.getMessage(), e);
        }
    }
}
