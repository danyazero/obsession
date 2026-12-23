import { readFileSync } from "node:fs";
import { describe, expect, test } from "vitest";
import { JavaException } from "../src/errors.ts";
import { equalsIgnoreCase, isBlank, strip, substring, trim } from "../src/strings.ts";

type Case = { name: string; function: string; arguments: (string | null)[]; expected: string | boolean };

type Part = { name: string; text: string; begin: number; end: number | null; expected: string | null; error: string | null };

function fixture<T = Case>(file: string): T[] {
    const url = new URL(`../../generator/src/test/resources/conformance/${file}`, import.meta.url);

    return JSON.parse(readFileSync(url, "utf8"));
}

const calls: Record<string, (value: string, other: string | null) => string | boolean> = {
    trim: value => trim(value),
    strip: value => strip(value),
    isBlank: value => isBlank(value),
    toUpperCase: value => value.toUpperCase(),
    toLowerCase: value => value.toLowerCase(),
    equalsIgnoreCase: (value, other) => equalsIgnoreCase(value, other),
};

describe("String calls", () => {
    test.each(fixture("strings.json"))("$name", ({ function: name, arguments: [value, other], expected }) => {
        expect(calls[name](value!, other ?? null)).toBe(expected);
    });
});

describe("substring", () => {
    test.each(fixture<Part>("substring.json"))("$name", ({ text, begin, end, expected, error }) => {
        const call = () => end === null ? substring(text, begin) : substring(text, begin, end);
        if (error !== null) {
            expect(call).toThrow(JavaException);
            expect(call).toThrow(error);
            return;
        }

        expect(call()).toBe(expected);
    });

    test("an index outside the text throws StringIndexOutOfBoundsException, as in Java", () => {
        const thrown = (() => { try { substring("abc", 4); } catch (error) { return error; } })();

        expect((thrown as JavaException).types).toContain("java.lang.StringIndexOutOfBoundsException");
        expect((thrown as JavaException).types).toContain("java.lang.IndexOutOfBoundsException");
    });
});
