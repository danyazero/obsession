package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.StatusOwner;

public sealed interface StatusExpression extends Expression
        permits StatusRead, FailedWith, DetailsOf, ClearError {

    StatusOwner owner();
}
