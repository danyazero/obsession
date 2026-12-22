import { readFileSync } from "node:fs";
import { describe, expect, test } from "vitest";
import { equalsIgnoreCase, isBlank, strip, trim } from "../src/strings.ts";

type Case = { name: string; function: string; arguments: (string | null)[]; expected: string | boolean };

function fixture(file: string): Case[] {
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
