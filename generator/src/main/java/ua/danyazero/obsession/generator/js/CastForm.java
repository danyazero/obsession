package ua.danyazero.obsession.generator.js;

import ua.danyazero.obsession.blueprint.NumericType;
import ua.danyazero.obsession.blueprint.expression.NumericCast;

enum CastForm {
    VALUE,
    TO_INT,
    TO_LONG,
    TO_FLOAT,
    LOW_32_BITS,
    LOW_16_BITS,
    LOW_8_BITS;

    static CastForm of(NumericCast cast) {
        return switch (cast.to()) {
            case BYTE -> cast.from() == NumericType.BYTE ? VALUE : LOW_8_BITS;
            case SHORT -> cast.from() == NumericType.SHORT || cast.from() == NumericType.BYTE ? VALUE : LOW_16_BITS;
            case INT -> switch (cast.from()) {
                case FLOAT, DOUBLE -> TO_INT;
                case LONG -> LOW_32_BITS;
                case BYTE, SHORT, INT -> VALUE;
            };
            case LONG -> cast.from() == NumericType.FLOAT || cast.from() == NumericType.DOUBLE ? TO_LONG : VALUE;
            case FLOAT -> switch (cast.from()) {
                case INT, LONG, DOUBLE -> TO_FLOAT;
                case BYTE, SHORT, FLOAT -> VALUE;
            };
            case DOUBLE -> VALUE;
        };
    }
}
