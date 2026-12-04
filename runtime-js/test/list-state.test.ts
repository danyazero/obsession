import {describe, expect, test} from "vitest";
import {effect, own} from "../src/scope.ts";
import {listState, ownerOf} from "../src/list-state.ts";

describe("list state", () => {
    test("holds a frozen copy of the first items, and an empty array for no items", () => {
        const first = [1, 2];
        const tasks = listState(first);

        expect(tasks()).toEqual([1, 2]);
        expect(tasks()).not.toBe(first);
        expect(Object.isFrozen(tasks())).toBe(true);
        expect(listState(null)()).toEqual([]);
    });

    test("gives the effects each new array", () => {
        const tasks = listState(["a"]);
        const seen: string[][] = [];
        const stop = own(() => effect(() => {
            seen.push([...tasks()]);
        }));

        tasks(["b"]);
        tasks.add("c");
        stop();

        expect(seen).toEqual([["a"], ["b"], ["b", "c"]]);
    });

    test("adds an item at the end and returns true, as List.add does", () => {
        const tasks = listState([1]);

        expect(tasks.add(2)).toBe(true);
        expect(tasks()).toEqual([1, 2]);
    });

    test("is the owner of each array that it holds, and of no other array", () => {
        const tasks = listState([1]);
        const first = tasks();
        tasks.add(2);

        expect(ownerOf(first)).toBe(tasks);
        expect(ownerOf(tasks())).toBe(tasks);
        expect(ownerOf([1, 2])).toBeUndefined();
    });
});
