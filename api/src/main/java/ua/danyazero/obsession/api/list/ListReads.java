package ua.danyazero.obsession.api.list;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target(ElementType.METHOD)
@Retention(RetentionPolicy.CLASS)
public @interface ListReads {

    Kind value();

    enum Kind {
        SIZE,
        EMPTY,
        COUNT,
        SUM_OF_INT,
        SUM_OF_DOUBLE
    }
}
