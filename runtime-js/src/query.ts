import { derive } from "./list-state.ts"

export interface Entry {
    readonly value: unknown;
    readonly at: number;
}

export type Stage = (entries: readonly Entry[]) => readonly Entry[];

export function query<T>(items: readonly T[] | null | undefined, stages: readonly Stage[]): readonly T[] {
    const root = items ?? [];
    let entries: readonly Entry[] = root.map((value, at) => ({ value, at }));
    for (const stage of stages) {
        entries = stage(entries);
    }

    return derive(Object.freeze(entries.map((entry) => entry.value)) as readonly T[], root, entries.map((entry) => entry.at));
}

export function where(predicate: (item: any) => unknown): Stage {
    return entries => entries.filter(entry => predicate(entry.value))
}

export function sortedBy(field: string): Stage {
    return entries => [...entries].sort((a, b) => compare((a.value as any)?.[field], (b.value as any)?.[field]));
}

export const reversed: Stage = entries => [...entries].reverse();

export function sumOfInt<T>(items: readonly T[], value: (item: T) => number): number {
    let sum = 0;
    for (const item of items) sum = (sum + value(item)) | 0;

    return sum;
}

export function sumOfDouble<T>(items: readonly T[], value: (item: T) => number): number {
    let sum = 0;
    for (const item of items) sum += value(item);

    return sum;
}

function compare(a: unknown, b: unknown): number {
    if (a == null || b == null) return a == null ? (b == null ? 0 : 1) : -1;
    if (a === 0 && b === 0) return Object.is(a, b) ? 0 : (Object.is(a, -0) ? -1 : 1);
    if ((a as any) < (b as any)) return -1;

    return (a as any) > (b as any) ? 1 : 0;
}