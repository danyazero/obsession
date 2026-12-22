import { readFileSync } from "node:fs";
import { describe, expect, test } from "vitest";
import { JavaException } from "../src/errors.ts";
import { formatDouble, intDivide } from "../src/number.ts";

type Case = { name: string; input: string; expected: string };

type Division = { name: string; dividend: number; divisor: number; quotient: number | null };

function fixture<T = Case>(file: string): T[] {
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
    test.each(fixture<Division>("int-division.json"))("$name", ({ dividend, divisor, quotient }) => {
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
