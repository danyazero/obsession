import { readFileSync } from "node:fs";
import { describe, expect, test } from "vitest";
import { JavaException, caught } from "../src/errors.ts";
import { parseByte, parseDouble, parseFloat, parseInt, parseLong, parseShort } from "../src/parse.ts";

type Whole = {
    name: string; text: string;
    asByte: number | null; asShort: number | null; asInt: number | null; asLong: number | null;
};

type Floating = { name: string; text: string; asDouble: string | null; asFloat: string | null };

function fixture<T>(file: string): T[] {
    const url = new URL(`../../generator/src/test/resources/conformance/${file}`, import.meta.url);

    return JSON.parse(readFileSync(url, "utf8"));
}

function thrownBy(call: () => unknown): JavaException {
    try {
        call();
    } catch (error) {
        return error as JavaException;
    }
    throw new Error("The call did not throw");
}

function expectParsed(expected: number | null, call: () => number): void {
    if (expected === null) {
        expect(caught(thrownBy(call), ["java.lang.NumberFormatException"])).toBe(true);
        return;
    }

    expect(call()).toBe(expected);
}

describe("a whole number from a text", () => {
    test.each(fixture<Whole>("parse-whole.json"))("$name", ({ text, asByte, asShort, asInt, asLong }) => {
        expectParsed(asByte, () => parseByte(text));
        expectParsed(asShort, () => parseShort(text));
        expectParsed(asInt, () => parseInt(text));
        expectParsed(asLong, () => parseLong(text));
    });

    test.each([parseByte, parseShort, parseInt, parseLong])("null throws NumberFormatException, as in Java", parse => {
        expectParsed(null, () => parse(null));
    });

    test("the message is the message of Java", () => {
        expect(thrownBy(() => parseInt("12abc")).message).toBe('For input string: "12abc"');
        expect(thrownBy(() => parseByte("200")).message).toBe('Value out of range. Value:"200" Radix:10');
    });

    test("the exception is also an IllegalArgumentException", () => {
        expect(caught(thrownBy(() => parseInt("a")), ["java.lang.IllegalArgumentException"])).toBe(true);
    });
});

describe("a floating number from a text", () => {
    test.each(fixture<Floating>("parse-floating.json"))("$name", ({ text, asDouble, asFloat }) => {
        expectParsed(asDouble === null ? null : Number(asDouble), () => parseDouble(text));
        expectParsed(asFloat === null ? null : Math.fround(Number(asFloat)), () => parseFloat(text));
    });

    test("the message is the message of Java", () => {
        expect(thrownBy(() => parseDouble("1,5")).message).toBe('For input string: "1,5"');
        expect(thrownBy(() => parseFloat(" ")).message).toBe("empty String");
    });
});
