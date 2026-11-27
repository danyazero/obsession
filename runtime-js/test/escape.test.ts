import { readFileSync } from "node:fs";
import { describe, expect, test } from "vitest";
import {escapeKey, escapeText, Keys, safeUrl} from "../src/escape.ts";

type Case<I, E> = { name: string; input: I; expected: E };

function fixture<I, E>(file: string): Case<I, E>[] {
    const url = new URL(`../../escape/src/test/resources/conformance/${file}`, import.meta.url);

    return JSON.parse(readFileSync(url, "utf8"));
}

describe("escape of text", () => {
    test.each(fixture<string, string>("escape-text.json"))("$name", ({ input, expected }) => {
        expect(escapeText(input)).toBe(expected);
    });
});

describe("escape of a key", () => {
    test.each(fixture<string, string>("escape-key.json"))("$name", ({ input, expected }) => {
        expect(escapeKey(input)).toBe(expected);
    });
});

describe("keys of one list", () => {
    test.each(fixture<unknown[], string[]>("keys.json"))("$name", ({ input, expected }) => {
        const keys = new Keys();

        expect(input.map((key) => keys.next(key))).toEqual(expected);
    });
});

describe("safe URL", () => {
    test.each(fixture<string, string>("safe-url.json"))("$name", ({ input, expected }) => {
        expect(safeUrl(input)).toBe(expected);
    });
});