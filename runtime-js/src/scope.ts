import { computed as memo, effect as react, effectScope, setActiveSub } from "alien-signals";

export type Dispose = () => void;

/** Owns disposers registered by one unit of runtime work. */
export class Scope {
    private readonly disposers = new Set<Dispose>();
    private disposed = false;

    add(dispose: Dispose): Dispose {
        let active = true;
        const stop = () => {
            if (!active) return;
            active = false;
            this.disposers.delete(stop);
            dispose();
        };

        if (this.disposed) stop();
        else this.disposers.add(stop);

        return stop;
    }

    dispose(): void {
        if (this.disposed) return;
        this.disposed = true;

        const errors: unknown[] = [];
        for (const stop of [...this.disposers].reverse()) {
            try {
                stop();
            } catch (error) {
                errors.push(error);
            }
        }
        if (errors.length === 1) throw errors[0];
        if (errors.length > 1) throw new AggregateError(errors, "Scope cleanup failed");
    }
}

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

export function effect(fn: () => void): Dispose {
    const owner = current;
    let failed = false;
    let error: unknown;

    const stop = effectScope(() => {
        try {
            react(() => {
                const previous = current;
                current = owner;
                try {
                    fn();
                } finally {
                    current = previous;
                }
            });
        } catch (cause) {
            failed = true;
            error = cause;
        }
    });

    if (failed) {
        try {
            stop();
        } catch (cleanupError) {
            throw new AggregateError([error, cleanupError], "Effect setup and cleanup failed");
        }
        throw error;
    }

    return stop;
}

export function computed<T>(owner: Scope, fn: () => T): () => T {
    const node = memo(() => fn());
    let holder: Dispose | undefined;
    let disposed = false;

    owner.add(() => {
        disposed = true;
        holder?.();
    });

    return () => {
        if (holder === undefined && !disposed) {
            const previous = setActiveSub(undefined);
            try {
                holder = effectScope(() => {
                    node();
                });
            } finally {
                setActiveSub(previous);
            }
        }

        return node();
    };
}

export function untracked<T>(fn: () => T): T {
    const previous = setActiveSub(undefined);
    try {
        return fn();
    } finally {
        setActiveSub(previous);
    }
}
