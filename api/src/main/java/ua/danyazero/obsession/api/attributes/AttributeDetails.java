package ua.danyazero.obsession.api.attributes;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Retention(RetentionPolicy.CLASS)
@Target(ElementType.METHOD)
public @interface AttributeDetails {
    String value();
    String jsValue();
    AttributeType type() default AttributeType.EFFECT;
    AttributeRole role() default AttributeRole.PLAIN;
    boolean presence() default true;
}
