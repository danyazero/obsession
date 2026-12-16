import {describe, expect, test} from "vitest";
import {effect, own} from "../src/scope.ts";
import {signal} from "alien-signals";
import {field, listState, ownerOf, stateOwner} from "../src/list-state.ts";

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

    test("a list in a field of an item has an owner, that reads the list of the item and gives the change to the item as a patch", () => {
        let value: unknown = {id: 1, box: {name: "a", nums: [7, 8]}};
        const patches: object[] = [];
        const item = {
            value: () => value,
            patch: (changes: object) => {
                patches.push(changes);
                value = {...(value as object), ...changes};
            },
        };

        const nums = field(item, "box", "nums");
        const owner = ownerOf(nums)!;
        owner([8]);

        expect(nums).toEqual([7, 8]);
        expect(patches).toEqual([{box: {name: "a", nums: [8]}}]);
        expect(owner()).toEqual([8]);
    });

    test("a list in a field of a state record has an owner, that puts a new record with the new list in the state", () => {
        const project = signal<object>({name: "a", team: {lead: "b", tasks: [1, 2]}});
        const before = project();

        const tasks = field(stateOwner(project), "team", "tasks");
        ownerOf(tasks)!([2]);

        expect(tasks).toEqual([1, 2]);
        expect(project()).toEqual({name: "a", team: {lead: "b", tasks: [2]}});
        expect(project()).not.toBe(before);
    });

    test("a list in a field that has no list is an empty list without an owner", () => {
        const empty = field({value: () => ({nums: null}), patch: () => {}}, "nums");

        expect(empty).toEqual([]);
        expect(ownerOf(empty)).toBeUndefined();
    });
});
