import {describe, expect, test} from "vitest";
import {effect, own} from "../src/scope.ts";
import {signal} from "alien-signals";
import {field, itemPlace, listState, ownerOf, stateOwner} from "../src/list-state.ts";
import {postStep, setValue, type Signal} from "../src/signals.ts";
import {JavaException} from "../src/errors.ts";

describe("list state", () => {
    test("holds a frozen copy of the first items, and null for no items", () => {
        const first = [1, 2];
        const tasks = listState(first);

        expect(tasks()).toEqual([1, 2]);
        expect(tasks()).not.toBe(first);
        expect(Object.isFrozen(tasks())).toBe(true);
        expect(listState(null)()).toBeNull();
        expect(listState(undefined)()).toBeNull();
    });

    test("gives the effects each new array", () => {
        const tasks = listState(["a"]);
        const seen: string[][] = [];
        const stop = own(() => effect(() => {
            seen.push([...tasks()!]);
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

    test("adds an item at the start, as List.addFirst does", () => {
        const tasks = listState([1]);

        tasks.addFirst(0);

        expect(tasks()).toEqual([0, 1]);
        expect(() => tasks.addFirst(null as unknown as number)).toThrow(JavaException);
        expect(tasks()).toEqual([0, 1]);
    });

    test("clears all the items", () => {
        const tasks = listState([1, 2]);

        tasks.clear();

        expect(tasks()).toEqual([]);
        expect(ownerOf(tasks()!)).toBe(tasks);
    });

    test("removes the items that match, and returns whether it removed one, as Collection.removeIf does", () => {
        const tasks = listState([1, 2, 3, 4]);
        const before = tasks();

        expect(tasks.removeIf(item => item % 2 === 0)).toBe(true);
        expect(tasks()).toEqual([1, 3]);
        expect(tasks.removeIf(item => item > 10)).toBe(false);
        expect(tasks()).toEqual([1, 3]);
        expect(before).toEqual([1, 2, 3, 4]);
    });

    test("never holds null, as a ReactiveList on the server: the items and add throw NullPointerException", () => {
        const tasks = listState([1]);

        for (const value of [null, undefined]) {
            expect(() => listState<unknown>([1, value])).toThrow(JavaException);
            expect(() => tasks([value as unknown as number])).toThrow(JavaException);
            expect(() => tasks.add(value as unknown as number)).toThrow(JavaException);
        }
        expect(tasks()).toEqual([1]);
    });

    test("without a list is null until it gets one, and each change of null throws NullPointerException, as in Java", () => {
        const tasks = listState<number>(null);

        expect(() => tasks.add(1)).toThrow(JavaException);
        expect(() => tasks.addFirst(1)).toThrow(JavaException);
        expect(() => tasks.clear()).toThrow(JavaException);
        expect(() => tasks.removeIf(() => true)).toThrow(JavaException);
        expect(tasks()).toBeNull();

        tasks([1]);
        expect(tasks()).toEqual([1]);
        tasks(null);
        expect(tasks()).toBeNull();
    });

    test("is the owner of each array that it holds, and of no other array", () => {
        const tasks = listState([1]);
        const first = tasks();
        tasks.add(2);

        expect(ownerOf(first!)).toBe(tasks);
        expect(ownerOf(tasks()!)).toBe(tasks);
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
        const owner = ownerOf(nums!)!;
        owner([8]);

        expect(nums).toEqual([7, 8]);
        expect(patches).toEqual([{box: {name: "a", nums: [8]}}]);
        expect(owner()).toEqual([8]);
    });

    test("a list in a field of a state record has an owner, that puts a new record with the new list in the state", () => {
        const project = signal<object>({name: "a", team: {lead: "b", tasks: [1, 2]}});
        const before = project();

        const tasks = field(stateOwner(project), "team", "tasks");
        ownerOf(tasks!)!([2]);

        expect(tasks).toEqual([1, 2]);
        expect(project()).toEqual({name: "a", team: {lead: "b", tasks: [2]}});
        expect(project()).not.toBe(before);
    });

    test("a list in a field that has no list is null", () => {
        expect(field({value: () => ({nums: null}), patch: () => {}}, "nums")).toBeNull();
        expect(field({value: () => ({}), patch: () => {}}, "nums")).toBeNull();
    });

    test("a list in a field of a null record throws NullPointerException, as in Java", () => {
        const patches: object[] = [];
        let project: unknown = {meta: {nums: [1]}};
        const nums = field({value: () => project, patch: (changes) => patches.push(changes)}, "meta", "nums");

        expect(() => field({value: () => ({meta: null}), patch: () => {}}, "meta", "nums")).toThrow(JavaException);
        expect(() => field({value: () => null, patch: () => {}}, "nums")).toThrow(JavaException);

        project = {meta: null};
        expect(() => ownerOf(nums!)!()).toThrow(JavaException);
        expect(() => ownerOf(nums!)!([2])).toThrow(JavaException);
        expect(patches).toEqual([]);
    });
});

describe("place of a row item", () => {
    function item(first: unknown) {
        const value = signal(first);
        const writes: string[] = [];

        return {
            value: () => value(),
            patch: (changes: object) => {
                writes.push("patch " + JSON.stringify(changes));
                value({...(value() as object), ...changes});
            },
            replace: (next: unknown) => {
                writes.push("replace " + JSON.stringify(next));
                value(next);
            },
            writes,
        };
    }

    test("reads the value at its path, and the whole item for an empty path", () => {
        const task = item({id: 1, title: "a", meta: {note: "n"}});

        expect(itemPlace(task, "title")()).toBe("a");
        expect(itemPlace(task, "meta", "note")()).toBe("n");
        expect(itemPlace(task)()).toEqual({id: 1, title: "a", meta: {note: "n"}});
    });

    test("writes one component of the item as a patch of that component", () => {
        const task = item({id: 1, title: "a"});

        itemPlace(task, "title")("b");

        expect(task.writes).toEqual(['patch {"title":"b"}']);
        expect(task.value()).toEqual({id: 1, title: "b"});
    });

    test("writes a deeper component as a patch with a new copy of each record on the path", () => {
        const meta = {note: "n", tags: {first: "x"}};
        const task = item({id: 1, meta});

        itemPlace(task, "meta", "tags", "first")("y");

        expect(task.writes).toEqual(['patch {"meta":{"note":"n","tags":{"first":"y"}}}']);
        expect(meta).toEqual({note: "n", tags: {first: "x"}});
    });

    test("writes the whole item as a replace for an empty path", () => {
        const task = item({id: 1, title: "a"});

        itemPlace(task)({id: 1, title: "b"});

        expect(task.writes).toEqual(['replace {"id":1,"title":"b"}']);
    });

    test("is a signal: an effect that reads it runs again only when its own component changes, and the writes in a value position work", () => {
        const task = item({id: 1, title: "a", count: 3});
        const title = itemPlace(task, "title");
        const seen: unknown[] = [];
        const stop = own(() => effect(() => {
            seen.push(title());
        }));

        expect(setValue(title, "b")).toBe("b");
        expect(postStep(itemPlace(task, "count") as Signal<number>, 1)).toBe(3);
        stop();

        expect(seen).toEqual(["a", "b"]);
        expect(task.value()).toEqual({id: 1, title: "b", count: 4});
    });

    test("a component of a null record cannot be read or written: it throws NullPointerException, as in Java", () => {
        const task = item({id: 1, meta: null});

        expect(() => itemPlace(task, "meta", "note")()).toThrow(JavaException);
        expect(() => itemPlace(task, "meta", "note")("x")).toThrow(JavaException);
        expect(task.writes).toEqual([]);
    });
});
