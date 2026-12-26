import { readFileSync } from "node:fs";
import { describe, expect, test } from "vitest";
import { JavaException } from "../src/errors.ts";
import { formatDouble, formatFloat, intDivide, intRemainder, toInt, toLong } from "../src/number.ts";

type Case = { name: string; input: string; expected: string };

type Division = { name: string; dividend: number; divisor: number; quotient: number | null };

type Remainders = {
    integral: { name: string; dividend: number; divisor: number; remainder: number | null }[];
    floating: { name: string; dividend: string; divisor: string; remainder: string }[];
};

type IntOperation = { name: string; operator: string; left: number; right: number; result: number };

type Casts = {
    fromDouble: { name: string; value: string; asInt: number; asLong: number; asShort: number; asByte: number; asFloat: string }[];
    fromLong: { name: string; value: number; asInt: number; asShort: number; asByte: number; asFloat: string }[];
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

describe("text of a float", () => {
    test.each(fixture("format-float.json"))("$name", ({ input, expected }) => {
        expect(formatFloat(Number(input))).toBe(expected);
    });

    test("null of a Float", () => {
        expect(formatFloat(null)).toBe("null");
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

describe("remainder", () => {
    const remainders = fixture<Remainders>("remainder.json");

    test.each(remainders.integral)("of an integral number: $name", ({ dividend, divisor, remainder }) => {
        if (remainder === null) {
            expect(() => intRemainder(dividend, divisor)).toThrow(JavaException);
            expect(() => intRemainder(dividend, divisor)).toThrow("/ by zero");
            return;
        }

        expect(intRemainder(dividend, divisor)).toBe(remainder);
    });

    test.each(remainders.floating)("of a double, as the generator prints it: $name", ({ dividend, divisor, remainder }) => {
        expect(Number(dividend) % Number(divisor)).toBe(Number(remainder));
    });

    test("remainder by zero throws ArithmeticException, as in Java", () => {
        const thrown = (() => { try { intRemainder(1, 0); } catch (error) { return error; } })();

        expect(thrown).toBeInstanceOf(JavaException);
        expect((thrown as JavaException).types).toContain("java.lang.ArithmeticException");
    });
});

describe("cast of a number", () => {
    const casts = fixture<Casts>("casts.json");

    test.each(casts.fromDouble)("$name, as the generator prints it", ({ value, asInt, asLong, asShort, asByte, asFloat }) => {
        expect(toInt(Number(value))).toBe(asInt);
        expect(toLong(Number(value))).toBe(asLong);
        expect((toInt(Number(value)) << 16) >> 16).toBe(asShort);
        expect((toInt(Number(value)) << 24) >> 24).toBe(asByte);
        expect(Math.fround(Number(value))).toBe(Number(asFloat));
    });

    test.each(casts.fromLong)("the long $name, as the generator prints it", ({ value, asInt, asShort, asByte, asFloat }) => {
        expect(value | 0).toBe(asInt);
        expect((value << 16) >> 16).toBe(asShort);
        expect((value << 24) >> 24).toBe(asByte);
        expect(Math.fround(value)).toBe(Number(asFloat));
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
