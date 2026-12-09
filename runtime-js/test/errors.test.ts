import { describe, expect, test } from "vitest";
import { caught, JavaException } from "../src/errors.ts";

const INVALID = ["app.Invalid", "java.lang.RuntimeException", "java.lang.Exception", "java.lang.Throwable", "java.lang.Object"];

describe("caught", () => {
    test("matches the class of the exception", () => {
        expect(caught(new JavaException("Title is too long", INVALID), ["app.Invalid"])).toBe(true);
    });

    test("matches a superclass, also Exception and Throwable", () => {
        const failure = new JavaException("Title is too long", INVALID);

        expect(caught(failure, ["java.lang.RuntimeException"])).toBe(true);
        expect(caught(failure, ["java.lang.Exception"])).toBe(true);
        expect(caught(failure, ["java.lang.Throwable"])).toBe(true);
    });

    test("matches if one type of a multi-catch matches", () => {
        expect(caught(new JavaException("No", INVALID), ["java.lang.IllegalStateException", "app.Invalid"])).toBe(true);
    });

    test("does not match another class", () => {
        expect(caught(new JavaException("No", INVALID), ["java.lang.IllegalStateException"])).toBe(false);
    });

    test("never matches an error of JavaScript", () => {
        for (const error of [new TypeError("x is undefined"), new Error("Exception"), "java.lang.Exception", undefined, null]) {
            expect(caught(error, ["java.lang.Exception", "java.lang.Throwable", "java.lang.Object"])).toBe(false);
        }
    });
});

describe("JavaException", () => {
    test("keeps the message, the types and the details", () => {
        const failure = new JavaException("Title is too long", INVALID, { field: "title" });

        expect(failure).toBeInstanceOf(Error);
        expect(failure.message).toBe("Title is too long");
        expect(failure.types).toEqual(INVALID);
        expect(Object.isFrozen(failure.types)).toBe(true);
        expect(failure.details).toEqual({ field: "title" });
    });

    test("has no details if the exception does not give them", () => {
        expect(new JavaException("No", INVALID).details).toBeUndefined();
    });
});
