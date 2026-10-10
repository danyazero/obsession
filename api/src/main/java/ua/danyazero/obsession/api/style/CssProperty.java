package ua.danyazero.obsession.api.style;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Retention(RetentionPolicy.CLASS)
@Target(ElementType.METHOD)
public @interface CssProperty {
    String value();

    String[] longhands() default {};

    String separator() default " ";
}
