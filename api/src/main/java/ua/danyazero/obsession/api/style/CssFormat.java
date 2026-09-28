package ua.danyazero.obsession.api.style;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * A {@link Css} value factory; {@code {n}} is the n-th argument's CSS text.
 */
@Retention(RetentionPolicy.CLASS)
@Target(ElementType.METHOD)
public @interface CssFormat {
    String value();

    String pattern() default "";
}
