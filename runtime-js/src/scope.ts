import { effect as react, effectScope, setActiveSub } from "alien-signals";

export type Dispose = () => void;

let current: Set<Dispose> | null = null;

export function own(fn: () => void): Dispose {
    const parent = current;
    const children = new Set<Dispose>();
    const previous = setActiveSub(undefined);
    let failed = false;
    let error: unknown;
    let stop: Dispose;

    current = children;
    try {
        stop = effectScope(() => {
            try {
                fn();
            } catch (cause) {
                failed = true;
                error = cause;
            }
        });
    } finally {
        current = parent;
        setActiveSub(previous);
    }

    let disposed = false;
    const dispose = () => {
        if (disposed) return;
        disposed = true;
        parent?.delete(dispose);

        const errors: unknown[] = [];
        try {
            stop();
        } catch (cause) {
            errors.push(cause);
        }
        for (const child of [...children].reverse()) {
            try {
                child();
            } catch (cause) {
                errors.push(cause);
            }
        }
        if (errors.length === 1) throw errors[0];
        if (errors.length > 1) throw new AggregateError(errors, "Scope cleanup failed");
    };
    parent?.add(dispose);

    if (failed) {
        try {
            dispose();
        } catch (cleanupError) {
            throw new AggregateError([error, cleanupError], "Scope setup and cleanup failed");
        }
        throw error;
    }

    return dispose;
}

export function onDispose(fn: Dispose): Dispose {
    const parent = current;
    let disposed = false;
    const dispose = () => {
        if (disposed) return;
        disposed = true;
        parent?.delete(dispose);
        fn();
    };
    parent?.add(dispose);
    return dispose;
}

export function effect(fn: () => void): Dispose {
    const owner = current;

    return react(() => {
        const previous = current;
        current = owner;
        try {
            fn();
        } finally {
            current = previous;
        }
    });
}
