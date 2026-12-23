package ua.danyazero.obsession.api.list;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target(ElementType.METHOD)
@Retention(RetentionPolicy.CLASS)
public @interface ListChanges {

    Kind value();

    enum Kind {
        ADD,
        CLEAR,
        REMOVE_IF
    }
}
