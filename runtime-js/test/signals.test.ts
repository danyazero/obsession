import { endBatch, signal, startBatch } from "alien-signals";
import { describe, expect, test } from "vitest";
import { effect, own } from "../src/owner.ts";
import { postStep, preStep, setValue } from "../src/signals.ts";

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
