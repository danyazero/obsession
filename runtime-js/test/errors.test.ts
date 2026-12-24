import { describe, expect, test } from "vitest";
import { caught, JavaException, nonNull, NULL_POINTER } from "../src/errors.ts";

const INVALID = ["app.Invalid", "java.lang.RuntimeException", "java.lang.Exception", "java.lang.Throwable", "java.lang.Object"];

describe("nonNull", () => {
    test("returns a value that is not null", () => {
        for (const value of ["", "a", 0, -0, NaN, false, { title: "a" }]) {
            expect(nonNull(value)).toBe(value);
        }
    });

    test("throws NullPointerException for null and undefined", () => {
        for (const value of [null, undefined]) {
            expect(() => nonNull(value)).toThrow(JavaException);
            try {
                nonNull(value);
            } catch (error) {
                expect(caught(error, ["java.lang.NullPointerException"])).toBe(true);
                expect(caught(error, ["java.lang.RuntimeException"])).toBe(true);
                expect(caught(error, ["java.lang.IllegalStateException"])).toBe(false);
            }
        }
    });

    test("has the types that the server sends for NullPointerException", () => {
        expect(NULL_POINTER).toEqual(["java.lang.NullPointerException", "java.lang.RuntimeException", "java.lang.Exception", "java.lang.Throwable"]);
    });
});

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

    test("has a null message if the exception has none", () => {
        expect(new JavaException(null, INVALID).message).toBeNull();
    });

    test("shows the message in the stack", () => {
        expect(new JavaException("Title is too long", INVALID).stack).toContain("Title is too long");
    });
});
