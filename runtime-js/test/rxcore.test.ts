import { signal } from "alien-signals";
import { describe, expect, test } from "vitest";
import { createComponent, effect, getOwner, memo, mergeProps, root, sharedConfig, untrack } from "../src/rxcore.ts";

describe("reactive core of dom-expressions", () => {
    test("root gives the result of the function and a dispose that stops its effects", () => {
        const count = signal(0);
        const seen: number[] = [];
        let dispose = () => {};

        const result = root((stop) => {
            dispose = stop;
            effect(() => seen.push(count()), undefined);
            return "done";
        });
        count(1);
        dispose();
        count(2);

        expect(result).toBe("done");
        expect(seen).toEqual([0, 1]);
    });

    test("root stops its effects when the function calls the dispose before it returns", () => {
        const count = signal(0);
        const seen: number[] = [];

        root((dispose) => {
            effect(() => seen.push(count()), undefined);
            dispose();
        });
        count(1);

        expect(seen).toEqual([0]);
    });

    test("effect gives each run the value of the run before it", () => {
        const count = signal(1);
        const seen: number[] = [];

        root((dispose) => {
            effect((previous: number) => {
                seen.push(previous);
                return previous + count();
            }, 10);
            count(2);
            dispose();
        });

        expect(seen).toEqual([10, 11]);
    });

    test("memo follows its sources", () => {
        const count = signal(2);
        const double = memo(() => count() * 2);

        count(3);

        expect(double()).toBe(6);
    });

    test("mergeProps keeps the getters of the sources", () => {
        const count = signal(1);
        const props = mergeProps({ a: 1 }, null, { get b() { return count(); } }) as { a: number; b: number };

        count(5);

        expect([props.a, props.b]).toEqual([1, 5]);
    });

    test("the other parts are the stubs of the runtime spec", () => {
        expect(sharedConfig).toEqual({});
        expect(getOwner()).toBeNull();
        expect(untrack(() => 4)).toBe(4);
        expect(createComponent((props: { n: number }) => props.n + 1, { n: 1 })).toBe(2);
    });
});
