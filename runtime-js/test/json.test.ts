import { describe, expect, test } from "vitest";
import { parseJson, writeJson } from "../src/json.ts";

describe("parseJson", () => {
    test("reads the numbers that JSON does not have, also in records and lists", () => {
        expect(parseJson(`{"a":{"$double":"NaN"},"b":[{"$double":"Infinity"},1.5],"c":{"d":{"$double":"-Infinity"}}}`))
            .toEqual({ a: NaN, b: [Infinity, 1.5], c: { d: -Infinity } });
        expect(parseJson(`{"$double":"NaN"}`)).toBeNaN();
    });

    test("keeps a text that looks like such a number", () => {
        expect(parseJson(`{"a":"NaN","b":["Infinity","-Infinity"]}`)).toEqual({ a: "NaN", b: ["Infinity", "-Infinity"] });
    });

    test("keeps an object that is not a tagged number", () => {
        const values = [{ $double: "1.5" }, { $double: null }, { $double: "NaN", unit: "m" }, {}, null];

        expect(parseJson(JSON.stringify(values))).toEqual(values);
    });
});

describe("writeJson", () => {
    test("writes the numbers that JSON does not have as text, also in records and lists", () => {
        expect(writeJson({ a: NaN, b: [Infinity, 1.5], c: { d: -Infinity } }))
            .toBe(`{"a":"NaN","b":["Infinity",1.5],"c":{"d":"-Infinity"}}`);
    });

    test("writes other values as JSON does", () => {
        const value = { a: "NaN", b: null, c: [true, 0, -2.5], d: undefined };

        expect(writeJson(value)).toBe(JSON.stringify(value));
    });
});
