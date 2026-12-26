import { endBatch, signal, startBatch } from "alien-signals";
import { describe, expect, test } from "vitest";
import { effect, own } from "../src/scope.ts";
import { postFloatStep, postIntStep, postStep, preFloatStep, preIntStep, preStep, setValue } from "../src/signals.ts";

describe("writes in a value position", () => {
    test.each([
        ["setValue", (count: ReturnType<typeof signal<number>>) => setValue(count, 7), 7, 7],
        ["preStep of an increment", (count: ReturnType<typeof signal<number>>) => preStep(count, 1), 4, 4],
        ["preStep of a decrement", (count: ReturnType<typeof signal<number>>) => preStep(count, -1), 2, 2],
        ["postStep of an increment", (count: ReturnType<typeof signal<number>>) => postStep(count, 1), 3, 4],
        ["postStep of a decrement", (count: ReturnType<typeof signal<number>>) => postStep(count, -1), 3, 2],
    ])("%s gives the value of the Java expression", (_, write, result, after) => {
        const count = signal(3);

        expect(write(count)).toBe(result);
        expect(count()).toBe(after);
    });

    test.each([
        ["preIntStep above the largest int", 2147483647, (count: ReturnType<typeof signal<number>>) => preIntStep(count, 1), -2147483648, -2147483648],
        ["postIntStep above the largest int", 2147483647, (count: ReturnType<typeof signal<number>>) => postIntStep(count, 1), 2147483647, -2147483648],
        ["preIntStep below the smallest int", -2147483648, (count: ReturnType<typeof signal<number>>) => preIntStep(count, -1), 2147483647, 2147483647],
        ["postIntStep below the smallest int", -2147483648, (count: ReturnType<typeof signal<number>>) => postIntStep(count, -1), -2147483648, 2147483647],
        ["preIntStep of a small int", 3, (count: ReturnType<typeof signal<number>>) => preIntStep(count, 1), 4, 4],
        ["postIntStep of a small int", 3, (count: ReturnType<typeof signal<number>>) => postIntStep(count, -1), 3, 2],
        ["preIntStep above the largest short", 32767, (count: ReturnType<typeof signal<number>>) => preIntStep(count, 1, 16), -32768, -32768],
        ["postIntStep below the smallest short", -32768, (count: ReturnType<typeof signal<number>>) => postIntStep(count, -1, 16), -32768, 32767],
        ["preIntStep below the smallest byte", -128, (count: ReturnType<typeof signal<number>>) => preIntStep(count, -1, 24), 127, 127],
        ["postIntStep above the largest byte", 127, (count: ReturnType<typeof signal<number>>) => postIntStep(count, 1, 24), 127, -128],
    ])("%s wraps like Java", (_, start, write, result, after) => {
        const count = signal(start);

        expect(write(count)).toBe(result);
        expect(count()).toBe(after);
    });

    test("a step of an int local, as the generator prints it, wraps like Java", () => {
        let n = 2147483647;
        expect(((n = (n + 1) | 0) - 1) | 0).toBe(2147483647);
        expect(n).toBe(-2147483648);
        expect(((n = (n - 1) | 0) + 1) | 0).toBe(-2147483648);
        expect(n).toBe(2147483647);
        expect((n = (n + 1) | 0)).toBe(-2147483648);
    });

    test.each([
        ["preFloatStep that a float cannot hold", 16777216, (count: ReturnType<typeof signal<number>>) => preFloatStep(count, 1), 16777216, 16777216],
        ["postFloatStep that rounds", Math.fround(0.1), (count: ReturnType<typeof signal<number>>) => postFloatStep(count, 1), Math.fround(0.1), Math.fround(1.1)],
    ])("%s rounds like Java", (_, start, write, result, after) => {
        const count = signal(start);

        expect(write(count)).toBe(result);
        expect(count()).toBe(after);
    });

    test("a postfix step of a float local, as the generator prints it, gives the value before the step", () => {
        let n = 16777216;
        expect([n, n = Math.fround(n + 1)][0]).toBe(16777216);
        expect(n).toBe(16777216);
    });

    test("runs the effects one time for the writes of one handler", () => {
        const count = signal(0);
        const seen: number[] = [];
        const dispose = own(() => effect(() => {
            seen.push(count());
        }));

        startBatch();
        try {
            postStep(count, 1);
            setValue(count, preStep(count, 1) * 10);
        } finally {
            endBatch();
        }
        dispose();

        expect(seen).toEqual([0, 20]);
    });
});
