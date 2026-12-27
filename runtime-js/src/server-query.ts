import { endBatch, signal, startBatch } from "alien-signals";
import { call, run } from "./call.ts";
import { JavaException } from "./errors.ts";
import type { Page } from "./page.ts";
import { type Scope, untracked } from "./scope.ts";
import type { Signal } from "./signals.ts";
import type { SavedQuery } from "./state.ts";
import { CallStatus } from "./status.ts";

export type Inputs = () => Record<string, unknown>;

export interface QueryAction {
    readonly name: string;
    readonly hash: string;
    readonly action: string;
    readonly inputs: Inputs;
}

type Read = { readonly args: Record<string, unknown> } | { readonly error: unknown };

type Answer = { readonly value: unknown } | { readonly error: unknown };

export class ServerQuery {
    readonly status = new CallStatus();
    readonly data: Signal<unknown> = signal<unknown>(null);
    private busy = false;
    private stopped = false;

    constructor(
        private readonly query: QueryAction,
        saved: SavedQuery | undefined,
        private readonly page: Page,
        scope: Scope,
    ) {
        scope.add(() => {
            this.stopped = true;
        });

        if (saved === undefined) this.update();
        else this.restore(saved);
    }

    private restore(saved: SavedQuery): void {
        if ("error" in saved) {
            const { message, types, details } = saved.error;
            this.status.fail(new JavaException(message, types, details));
            return;
        }

        this.data(saved.value);
    }

    private update(): void {
        this.send().catch((error: unknown) => this.page.failQuery(this.query.name, error));
    }

    private async send(): Promise<void> {
        const read = untracked(() => this.read());
        if ("error" in read) {
            this.finish(read);
            return;
        }

        this.busy = true;
        this.status.enter();
        const answer = await this.ask(read.args);
        if (!this.stopped) this.finish(answer);
    }

    private async ask(args: Record<string, unknown>): Promise<Answer> {
        const { hash, action } = this.query;
        try {
            const { value } = await run(await call(null, hash, [{ action, args: () => args }]), 0);
            return { value: value ?? null };
        } catch (error) {
            return { error };
        }
    }

    private finish(answer: Answer): void {
        if ("error" in answer) this.page.failQuery(this.query.name, answer.error);

        startBatch();
        try {
            if (!("error" in answer)) this.data(answer.value);
            else if (answer.error instanceof JavaException) this.status.fail(answer.error);
            if (this.busy) {
                this.busy = false;
                this.status.leave();
            }
        } finally {
            endBatch();
        }
    }

    private read(): Read {
        try {
            return { args: this.query.inputs() };
        } catch (error) {
            return { error };
        }
    }
}
