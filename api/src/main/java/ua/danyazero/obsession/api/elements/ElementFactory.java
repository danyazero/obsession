package ua.danyazero.obsession.api.elements;

import ua.danyazero.obsession.blueprint.expression.TagKind;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target(ElementType.METHOD)
@Retention(RetentionPolicy.CLASS)
public @interface ElementFactory {

    String value();

    TagKind kind() default TagKind.NORMAL;

}
