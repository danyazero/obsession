package ua.danyazero.obsession.spring.pages;

import ua.danyazero.obsession.api.js.JsFunction;
import ua.danyazero.obsession.api.js.JsModule;
import ua.danyazero.obsession.api.js.Side;

@JsModule("acme-forms/validators.js")
public final class Validators {

    private Validators() { }

    @JsFunction
    public static native boolean valid(String value);

    @JsFunction(server = Side.JAVA)
    public static boolean ready(String value) {
        return !value.isBlank();
    }
}
