export interface Signal<T> {
    (): T;
    (value: T): void;
}

export function setValue<T>(signal: Signal<T>, value: T): T {
    signal(value);
    return value;
}

export function preStep(signal: Signal<number>, delta: number): number {
    const next = signal() + delta;
    signal(next);
    return next;
}

export function postStep(signal: Signal<number>, delta: number): number {
    const previous = signal();
    signal(previous + delta);
    return previous;
}

export function preIntStep(signal: Signal<number>, delta: number, shift = 0): number {
    const next = ((signal() + delta) << shift) >> shift;
    signal(next);
    return next;
}

export function postIntStep(signal: Signal<number>, delta: number, shift = 0): number {
    const previous = signal();
    signal(((previous + delta) << shift) >> shift);
    return previous;
}

export function preFloatStep(signal: Signal<number>, delta: number): number {
    const next = Math.fround(signal() + delta);
    signal(next);
    return next;
}

export function postFloatStep(signal: Signal<number>, delta: number): number {
    const previous = signal();
    signal(Math.fround(previous + delta));
    return previous;
}
