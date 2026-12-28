package ua.danyazero.obsession.api.list;

import ua.danyazero.obsession.blueprint.ListStepKind;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target(ElementType.METHOD)
@Retention(RetentionPolicy.CLASS)
@interface ListStep {
    ListStepKind value();
}
