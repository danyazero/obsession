import {computed, signal} from "alien-signals";
import type {Signal} from "./signals.ts";
import {nonNull} from "./errors.ts";

export interface ListOwner<T> {
    (): readonly T[] | null;

    (items: readonly T[]): void;
}

export interface ListState<T> extends ListOwner<T> {
    (items: readonly T[] | null | undefined): void;

    add(item: T): boolean;

    addFirst(item: T): void;

    clear(): void;

    removeIf(predicate: (item: T) => unknown): boolean;
}

interface Owner {
    value(): unknown;

    patch(changes: object): void;
}

interface Item extends Owner {
    replace(value: unknown): void;
}

const owners = new WeakMap<readonly unknown[], ListOwner<unknown>>();
const positions = new WeakMap<readonly unknown[], readonly number[]>();

export function listState<T>(first: readonly T[] | null | undefined): ListState<T> {
    const items = signal<readonly T[] | null>(null);
    const state = function (...args: [] | [readonly T[] | null | undefined]) {
        if (args.length === 0) return items();

        const given = args[0] ?? null;
        if (given === null) return items(null);

        const next = Object.freeze([...given].map(item => nonNull(item)));
        owners.set(next, state as ListState<unknown>);
        items(next);
    } as ListState<T>;
    state.add = (item: T) => {
        state([...nonNull(state()), nonNull(item)]);
        return true;
    };
    state.addFirst = (item: T) => {
        state([nonNull(item), ...nonNull(state())]);
    };
    state.clear = () => {
        nonNull(state());
        state([]);
    };
    state.removeIf = (predicate: (item: T) => unknown) => {
        const before = nonNull(state());
        const kept = before.filter(item => !predicate(item));
        if (kept.length === before.length) return false;

        state(kept);
        return true;
    };
    state(first);

    return state;
}

export function stateOwner(state: Signal<unknown>): Owner {
    return {
        value: () => state(),
        patch: (changes) => state({...(state() as object), ...changes}),
    };
}

export function itemPlace(item: Item, ...path: string[]): Signal<unknown> {
    const value = computed(() => path.reduce((record, name) => (nonNull(record) as Record<string, unknown>)[name], item.value()));

    return function (...args: [] | [unknown]) {
        if (args.length === 0) return value();
        if (path.length === 0) return item.replace(args[0]);

        const [name, ...rest] = path;
        item.patch({[name]: put((item.value() as Record<string, unknown>)[name], rest, args[0])});
    } as Signal<unknown>;
}

export function ownerOf(items: readonly unknown[]): ListOwner<unknown> | undefined {
    return owners.get(items);
}

export function field(item: Owner, ...path: [string, ...string[]]): readonly unknown[] | null {
    const items = read(item.value(), path);
    if (items === null) return null;

    owners.set(items, function (...args: [] | [readonly unknown[]]) {
        if (args.length === 0) return read(item.value(), path);

        const [name, ...rest] = path;
        item.patch({[name]: put((item.value() as Record<string, unknown>)[name], rest, args[0])});
    } as ListOwner<unknown>);

    return items;
}

function read(value: unknown, path: readonly string[]): readonly unknown[] | null {
    for (const name of path) value = (nonNull(value) as Record<string, unknown>)[name];

    return (value ?? null) as readonly unknown[] | null;
}

function put(value: unknown, path: readonly string[], next: unknown): unknown {
    if (path.length === 0) return next;

    const record = nonNull(value) as Record<string, unknown>;
    const [name, ...rest] = path;
    return {...record, [name]: put(record[name], rest, next)};
}

export function derive<T>(items: readonly T[], from: readonly unknown[], at: readonly number[]): readonly T[] {
    const owner = owners.get(from);
    if (owner === undefined) return items;

    const before = positions.get(from);
    owners.set(items, owner);
    positions.set(items, before === undefined ? at : at.map((i) => before[i]));

    return items;
}

export function positionIn(items: readonly unknown[], index: number): number {
    return positions.get(items)?.[index] ?? index;
}