import { readFileSync } from "node:fs";
import { describe, expect, test } from "vitest";
import { JavaException } from "../src/errors.ts";
import { formatDouble, intDivide, toInt, toLong } from "../src/number.ts";

type Case = { name: string; input: string; expected: string };

type Division = { name: string; dividend: number; divisor: number; quotient: number | null };

type IntOperation = { name: string; operator: string; left: number; right: number; result: number };

type Casts = {
    fromDouble: { name: string; value: string; asInt: number; asLong: number; asShort: number; asByte: number }[];
    fromLong: { name: string; value: number; asInt: number; asShort: number; asByte: number }[];
};

function fixture<T = Case[]>(file: string): T {
    const url = new URL(`../../generator/src/test/resources/conformance/${file}`, import.meta.url);

    return JSON.parse(readFileSync(url, "utf8"));
}

describe("text of a double", () => {
    test.each(fixture("format-double.json"))("$name", ({ input, expected }) => {
        expect(formatDouble(Number(input))).toBe(expected);
    });

    test("null of a Double", () => {
        expect(formatDouble(null)).toBe("null");
    });
});

describe("division of an int", () => {
    test.each(fixture<Division[]>("int-division.json"))("$name", ({ dividend, divisor, quotient }) => {
        if (quotient === null) {
            expect(() => intDivide(dividend, divisor)).toThrow(JavaException);
            expect(() => intDivide(dividend, divisor)).toThrow("/ by zero");
            return;
        }

        expect(intDivide(dividend, divisor)).toBe(quotient);
    });

    test("division by zero throws ArithmeticException, as in Java", () => {
        const thrown = (() => { try { intDivide(1, 0); } catch (error) { return error; } })();

        expect(thrown).toBeInstanceOf(JavaException);
        expect((thrown as JavaException).types).toContain("java.lang.ArithmeticException");
        expect((thrown as JavaException).types).toContain("java.lang.RuntimeException");
    });
});

describe("cast of a number", () => {
    const casts = fixture<Casts>("casts.json");

    test.each(casts.fromDouble)("$name, as the generator prints it", ({ value, asInt, asLong, asShort, asByte }) => {
        expect(toInt(Number(value))).toBe(asInt);
        expect(toLong(Number(value))).toBe(asLong);
        expect((toInt(Number(value)) << 16) >> 16).toBe(asShort);
        expect((toInt(Number(value)) << 24) >> 24).toBe(asByte);
    });

    test.each(casts.fromLong)("the long $name, as the generator prints it", ({ value, asInt, asShort, asByte }) => {
        expect(value | 0).toBe(asInt);
        expect((value << 16) >> 16).toBe(asShort);
        expect((value << 24) >> 24).toBe(asByte);
    });
});

describe("int arithmetic, as the generator prints it", () => {
    test.each(fixture<IntOperation[]>("int-arithmetic.json"))("$name", ({ operator, left, right, result }) => {
        const printed = {
            "+": () => (left + right) | 0,
            "-": () => (left - right) | 0,
            "*": () => Math.imul(left, right),
            "/": () => intDivide(left, right) | 0,
            "neg": () => -left | 0,
        }[operator];

        expect(printed?.()).toBe(result);
    });
});
