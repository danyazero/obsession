package ua.danyazero.obsession.api.query;

import ua.danyazero.obsession.blueprint.QueryStepKind;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target(ElementType.METHOD)
@Retention(RetentionPolicy.CLASS)
@interface QueryStep {
    QueryStepKind value();
}
