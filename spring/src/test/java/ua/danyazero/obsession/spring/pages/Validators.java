package ua.danyazero.obsession.spring.pages;

import ua.danyazero.obsession.api.js.JsFunction;
import ua.danyazero.obsession.api.js.JsModule;

@JsModule("acme-forms/validators.js")
public final class Validators {

    private Validators() { }

    @JsFunction
    public static native boolean valid(String value);
}
