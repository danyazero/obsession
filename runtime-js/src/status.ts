import { endBatch, signal, startBatch } from "alien-signals";
import type { JavaException } from "./errors.ts";
import { untracked } from "./scope.ts";

export class CallStatus {
    private readonly calls = signal(0);
    private readonly failure = signal<JavaException | null>(null);

    pending(): boolean {
        return this.calls() > 0;
    }

    error(): string | null {
        return this.failure()?.message ?? null;
    }

    failed(): boolean {
        return this.failure() !== null;
    }

    failedWith(type: string): boolean {
        return this.failure()?.types.includes(type) ?? false;
    }

    details(type: string): unknown {
        const failure = this.failure();
        return failure !== null && failure.types.includes(type) ? failure.details ?? null : null;
    }

    clear(): void {
        this.failure(null);
    }

    enter(): void {
        startBatch();
        try {
            this.failure(null);
            this.calls(untracked(() => this.calls()) + 1);
        } finally {
            endBatch();
        }
    }

    leave(): void {
        this.calls(untracked(() => this.calls()) - 1);
    }

    fail(exception: JavaException): void {
        this.failure(exception);
    }
}

export class HandlerStatus extends CallStatus {
    constructor(readonly handler: string) {
        super();
    }
}
