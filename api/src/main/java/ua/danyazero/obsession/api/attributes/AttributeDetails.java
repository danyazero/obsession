package ua.danyazero.obsession.api.attributes;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import ua.danyazero.obsession.blueprint.AttributeKind;

@Retention(RetentionPolicy.CLASS)
@Target(ElementType.METHOD)
public @interface AttributeDetails {
    String value();
    String jsValue();
    AttributeType type() default AttributeType.EFFECT;
    AttributeKind kind() default AttributeKind.VALUE;
    boolean delegated() default false;
}
