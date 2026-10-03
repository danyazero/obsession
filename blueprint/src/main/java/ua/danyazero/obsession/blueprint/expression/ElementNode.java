package ua.danyazero.obsession.blueprint.expression;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public record ElementNode(
        String tag,
        TagKind kind,
        List<Attribute> attributes,
        List<EventAttribute> events,
        List<StyleVariable> styles,
        List<Expression> children
) implements Expression {

    public ElementNode {
        attributes = List.copyOf(attributes);
        events = List.copyOf(events);
        styles = List.copyOf(styles);
        children = List.copyOf(children);
    }

    @Override
    public Set<String> reactiveRefs() {
        return Stream.of(attributes, events, styles, children)
                .flatMap(List::stream)
                .map(Expression::reactiveRefs)
                .flatMap(Set::stream)
                .collect(Collectors.toUnmodifiableSet());
    }

    public static Builder builder(String tag, TagKind kind) {
        return new Builder(tag, kind);
    }

    public static final class Builder {
        private final String tag;
        private final TagKind kind;
        private final List<Attribute> attributes = new ArrayList<>();
        private final List<EventAttribute> events = new ArrayList<>();
        private final List<StyleVariable> styles = new ArrayList<>();
        private final List<Expression> children = new ArrayList<>();

        private Builder(String tag, TagKind kind) {
            this.tag = tag;
            this.kind = kind;
        }

        public Builder addChild(Expression child) {
            children.add(child);
            return this;
        }

        public Builder addAttribute(Attribute attribute) {
            attributes.add(attribute);
            return this;
        }

        public Builder addEvent(EventAttribute event) {
            events.add(event);
            return this;
        }

        public Builder addStyle(StyleVariable style) {
            styles.add(style);
            return this;
        }

        public ElementNode build() {
            return new ElementNode(tag, kind, attributes, events, styles, children);
        }
    }

}
