package ua.danyazero.obsession.api.style;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Retention(RetentionPolicy.CLASS)
@Target(ElementType.METHOD)
public @interface CssCustom {
    String PROPERTY = "-{0,2}[a-zA-Z][a-zA-Z0-9-]*";
    String VALUE = "[^;{}<>\"\\\\]+";
}
