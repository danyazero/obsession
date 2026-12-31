import { readFileSync } from "node:fs";
import { describe, expect, test } from "vitest";
import { toInt, toLong } from "../src/number.ts";

type Case = { name: string; function: string; arguments: string[]; expected: string };

const calls: Record<string, (...values: number[]) => number> = {
    MATH_ABS_INT: value => Math.abs(value) | 0,
    MATH_ABS_LONG: Math.abs,
    MATH_ABS_FLOAT: Math.abs,
    MATH_ABS_DOUBLE: Math.abs,
    MATH_MIN_INT: Math.min,
    MATH_MIN_LONG: Math.min,
    MATH_MIN_DOUBLE: Math.min,
    MATH_MAX_INT: Math.max,
    MATH_MAX_FLOAT: Math.max,
    MATH_MAX_DOUBLE: Math.max,
    MATH_ROUND_FLOAT: value => toInt(Math.round(value)),
    MATH_ROUND_DOUBLE: value => toLong(Math.round(value)),
    MATH_SIGNUM_FLOAT: Math.sign,
    MATH_SIGNUM_DOUBLE: Math.sign,
    MATH_FLOOR: Math.floor,
    MATH_CEIL: Math.ceil,
    MATH_SQRT: Math.sqrt,
    MATH_EXP: Math.exp,
    MATH_LOG: Math.log,
    MATH_LOG10: Math.log10,
    MATH_POW: Math.pow,
};

const cases: Case[] = JSON.parse(readFileSync(
    new URL("../../generator/src/test/resources/conformance/math.json", import.meta.url), "utf8"));

describe("Math calls", () => {
    test.each(cases)("$name", ({ function: name, arguments: values, expected }) => {
        expect(calls[name](...values.map(Number))).toBe(Number(expected));
    });
});
