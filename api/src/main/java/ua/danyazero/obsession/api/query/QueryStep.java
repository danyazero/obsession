package ua.danyazero.obsession.api.query;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target(ElementType.METHOD)
@Retention(RetentionPolicy.CLASS)
public @interface QueryStep {

    Kind value();

    enum Kind {
        OF,
        DEBOUNCE,
        ENABLED
    }
}
