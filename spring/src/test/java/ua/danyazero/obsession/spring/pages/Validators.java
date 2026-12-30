package ua.danyazero.obsession.spring.pages;

import ua.danyazero.obsession.api.js.JsFunction;
import ua.danyazero.obsession.api.js.JsModule;
import ua.danyazero.obsession.api.js.Side;

import java.util.function.Consumer;
import java.util.function.IntPredicate;

@JsModule("acme-forms/validators.js")
public final class Validators {

    private Validators() { }

    @JsFunction
    public static native boolean valid(String value);

    @JsFunction
    public static native void check(String value, IntPredicate isEnough, Consumer<String> onResult);

    @JsFunction(server = Side.JAVA)
    public static boolean ready(String value) {
        return !value.isBlank();
    }
}
