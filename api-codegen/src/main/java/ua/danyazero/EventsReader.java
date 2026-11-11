package ua.danyazero;

import com.fasterxml.jackson.annotation.JsonProperty;
import tools.jackson.core.type.TypeReference;

import java.util.List;

class EventsReader extends Reader<List<EventsReader.Event>> {

    public static List<EventsReader.Event> read() {
        return new EventsReader().readResource();
    }

    @Override
    String resourceName() {
        return "events.yaml";
    }

    @Override
    TypeReference<List<Event>> typeReference() {
        return new TypeReference<>() {};
    }

    public record Event(
            @JsonProperty(required = true) String method,
            @JsonProperty(required = true) String html,
            @JsonProperty(required = true) String js,
            @JsonProperty(required = true) boolean delegated
    ) { }

}
