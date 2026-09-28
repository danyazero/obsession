package ua.danyazero.obsession.api.style;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * A CSS property setter; the compiler prints {@code value: args joined by separator}.
 */
@Retention(RetentionPolicy.CLASS)
@Target(ElementType.METHOD)
public @interface CssProperty {
    String value();

    /** Every property this one overrides, transitively; generated from the direct longhands in the spec. */
    String[] longhands() default {};

    String separator() default " ";
}
