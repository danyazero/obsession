import { readFileSync } from "node:fs";
import { describe, expect, test } from "vitest";
import { listState, ownerOf, positionIn } from "../src/list-state.ts";
import { query, reversed, sortedBy, type Stage, sumOfDouble, sumOfInt, where } from "../src/query.ts";

type Row = { id: number; title?: string | null; score?: number | null; done?: boolean | null; day?: string; time?: string; at?: string | null };
type Case = { name: string; items: Row[]; stages: Record<string, unknown>[]; expected: number[] };

function fixture(): Case[] {
    const url = new URL("../../escape/src/test/resources/conformance/list-stages.json", import.meta.url);

    return JSON.parse(readFileSync(url, "utf8"));
}

function stage(step: Record<string, unknown>): Stage {
    if ("reversed" in step) return reversed;
    if (step.where === "done") return where((row: Row) => row.done === true);

    return sortedBy(String(step.sortedBy));
}

describe("stages of a list", () => {
    test.each(fixture())("$name", ({ items, stages, expected }) => {
        expect(query(items, stages.map(stage)).map((row) => row.id)).toEqual(expected);
    });
});

describe("query", () => {
    test("a list without a value is an empty list", () => {
        expect(query(null, [reversed])).toEqual([]);
        expect(query(undefined, [])).toEqual([]);
    });

    test("the result is frozen and the root does not change", () => {
        const root = [{ id: 2 }, { id: 1 }];
        const result = query(root, [sortedBy("id")]);

        expect(Object.isFrozen(result)).toBe(true);
        expect(root.map((row) => row.id)).toEqual([2, 1]);
    });

    test("the result of a list state has the owner of the state", () => {
        const tasks = listState([{ id: 1, done: true }, { id: 2, done: false }]);

        expect(ownerOf(query(tasks(), [where((row: Row) => row.done)]))).toBe(tasks);
        expect(ownerOf(query(tasks(), []))).toBe(tasks);
    });

    test("the result of a list state knows the place of each item in the state, through a query of a query", () => {
        const nums = listState([7, 8, 7]);
        const shown = query(query(nums(), [reversed]), [where((n: number) => n === 7)]);

        expect(shown).toEqual([7, 7]);
        expect([0, 1].map((i) => positionIn(shown, i))).toEqual([2, 0]);
    });

    test("the result of a plain array has no owner", () => {
        expect(ownerOf(query([{ id: 1 }], [reversed]))).toBeUndefined();
    });
});
type Sums = {
    int: { name: string; values: number[]; sum: number }[];
    double: { name: string; values: string[]; sum: string }[];
};

function sums(): Sums {
    const url = new URL("../../escape/src/test/resources/conformance/list-sums.json", import.meta.url);

    return JSON.parse(readFileSync(url, "utf8"));
}

describe("sum of a list, as in Java", () => {
    test.each(sums().int)("int: $name", ({ values, sum }) => {
        expect(sumOfInt(values, (value: number) => value)).toBe(sum);
    });

    test.each(sums().double)("double: $name", ({ values, sum }) => {
        expect(sumOfDouble(values.map(Number), (value: number) => value)).toBe(Number(sum));
    });
});

describe("sum of a list", () => {
    test("an int sum wraps on each item, as a loop over int in Java", () => {
        expect(sumOfInt([2147483647, 1, -1], (value: number) => value)).toBe(2147483647);
        expect(sumOfInt([2147483647, 1], (value: number) => value)).toBe(-2147483648);
        expect(sumOfInt([], (value: number) => value)).toBe(0);
    });

    test("a double sum adds the items in their order, with no compensation, as a loop over double in Java", () => {
        expect(sumOfDouble([1e16, 1, 1, 1, 1], (value: number) => value)).toBe(1e16);
        expect(sumOfDouble([0.1, 0.2], (value: number) => value)).toBe(0.30000000000000004);
        expect(Object.is(sumOfDouble([-0], (value: number) => value), 0)).toBe(true);
    });

    test("the value of each item comes from the function", () => {
        expect(sumOfInt([{ qty: 2, price: 450 }, { qty: 1, price: 1299 }], line => line.qty * line.price)).toBe(2199);
    });
});
