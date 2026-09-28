package ua.danyazero.obsession.api;

import ua.danyazero.obsession.api.component.StaticComponent;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface Page {

    String lang() default "en";

    String charset() default "UTF-8";

    String title() default "";

    Class<? extends StaticComponent> head() default StaticComponent.class;
}
