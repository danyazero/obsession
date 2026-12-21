import { readFileSync } from "node:fs";
import { describe, expect, test } from "vitest";
import { formatDouble } from "../src/number.ts";

type Case = { name: string; input: string; expected: string };

function fixture(file: string): Case[] {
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
