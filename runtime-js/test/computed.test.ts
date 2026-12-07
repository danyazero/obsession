import {computed as memo, signal} from "alien-signals";
import {describe, expect, test} from "vitest";
import {computed, effect, own, Scope} from "../src/scope.ts";

describe("computed", () => {
    test("calculates the value at the first read, and not before", () => {
        let runs = 0;
        const open = computed(new Scope(), () => ++runs);

        expect(runs).toBe(0);
        expect(open()).toBe(1);
        expect(open()).toBe(1);
        expect(runs).toBe(1);
    });

    test("calculates the value again at the next read after a change", () => {
        const tasks = signal([1, 2, 3]);
        let runs = 0;
        const count = computed(new Scope(), () => {
            runs++;
            return tasks().length;
        });

        expect(count()).toBe(3);
        tasks([1]);
        expect(runs).toBe(1);
        expect(count()).toBe(1);
        expect(runs).toBe(2);
    });

    test("does not run an effect that reads it, when the new value is equal to the old value", () => {
        const tasks = signal([1, 2, 3]);
        const count = computed(new Scope(), () => tasks().length);
        const seen: number[] = [];
        const stop = own(() => effect(() => {
            seen.push(count());
        }));

        tasks([4, 5, 6]);
        tasks([4]);
        stop();

        expect(seen).toEqual([3, 1]);
    });

    test("leaves its dependencies when its owner is disposed, also when only a handler reads it", () => {
        const source = signal(1);
        let runs = 0;
        const inner = memo(() => {
            runs++;
            return source();
        });
        const owner = new Scope();
        const outer = computed(owner, () => inner() * 2);

        expect(outer()).toBe(2);
        inner();
        expect(runs).toBe(1);

        owner.dispose();
        inner();

        expect(runs).toBe(2);
    });

    test("stays a subscriber of its dependencies while its owner lives, after an effect that read it stops", () => {
        const source = signal(1);
        let runs = 0;
        const inner = memo(() => {
            runs++;
            return source();
        });
        const owner = new Scope();
        const outer = computed(owner, () => inner() * 2);
        const stop = own(() => effect(() => {
            outer();
        }));

        stop();
        inner();
        expect(runs).toBe(1);

        owner.dispose();
        inner();
        expect(runs).toBe(2);
    });
});
