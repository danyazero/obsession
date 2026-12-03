import { derive } from "./list-state.ts"

export type Stage = (items: readonly unknown[]) => readonly unknown[];

export function query<T>(items: readonly T[] | null | undefined, stages: readonly Stage[]): readonly T[] {
    const root = items ?? [];
    let result: readonly unknown[] = root;
    for (const stage of stages) {
        result = stage(result);
    }

    return derive(Object.freeze([...result]) as readonly T[], root)
}

export function where(predicate: (item: any) => unknown): Stage {
    return items => items.filter(item => predicate(item))
}

export function sortedBy(field: string): Stage {
    return items => [...items].sort((a, b) => compare((a as any)?.[field], (b as any)?.[field]));
}

export const reversed: Stage = items => [...items].reverse();

function compare(a: unknown, b: unknown): number {
    if (a == null || b == null) return a == null ? (b == null ? 0 : 1) : -1;
    if (a === 0 && b === 0) return Object.is(a, b) ? 0 : (Object.is(a, -0) ? -1 : 1);
    if ((a as any) < (b as any)) return -1;

    return (a as any) > (b as any) ? 1 : 0;
}