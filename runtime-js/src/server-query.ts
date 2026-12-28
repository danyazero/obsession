import { endBatch, signal, startBatch } from "alien-signals";
import { call, run } from "./call.ts";
import { isChoosing } from "./choice.ts";
import { JavaException } from "./errors.ts";
import { writeJson } from "./json.ts";
import { listState } from "./list-state.ts";
import type { Page } from "./page.ts";
import { effect, type Scope, untracked } from "./scope.ts";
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

export interface QueryOptions {
    readonly list?: boolean;
    readonly debounce?: number;
    readonly enabled?: () => boolean;
}

type Read =
    | { readonly args: Record<string, unknown>; readonly text: string }
    | { readonly error: unknown }
    | { readonly disabled: true };

type Answer = { readonly value: unknown } | { readonly error: unknown };

export class ServerQuery {
    readonly status = new CallStatus();
    readonly data: Signal<unknown>;
    private current: string | null = null;
    private last = 0;
    private busy = false;
    private scheduled = false;
    private forced = false;
    private chosen = false;
    private stopped = false;
    private timer: ReturnType<typeof setTimeout> | undefined;

    constructor(
        private readonly query: QueryAction,
        private readonly options: QueryOptions,
        saved: SavedQuery | undefined,
        private readonly page: Page,
        scope: Scope,
    ) {
        this.data = options.list ? listState<unknown>(null) as Signal<unknown> : signal<unknown>(null);
        scope.add(() => {
            this.stopped = true;
            clearTimeout(this.timer);
        });

        if (saved === undefined) this.update();
        else this.restore(saved);
        this.watch(scope);
    }

    refetch(): void {
        this.forced = true;
        this.schedule();
    }

    private restore(saved: SavedQuery): void {
        if ("error" in saved) {
            const { message, types, details } = saved.error;
            this.status.fail(new JavaException(message, types, details));
            return;
        }

        this.data(saved.value);
        const read = untracked(() => this.read());
        if ("text" in read) this.current = read.text;
    }

    private watch(scope: Scope): void {
        let first = true;
        scope.add(effect(() => {
            this.read();
            if (!first) this.schedule();
            first = false;
        }));
    }

    private schedule(): void {
        this.chosen ||= isChoosing();
        if (this.scheduled) return;

        this.scheduled = true;
        queueMicrotask(() => {
            this.scheduled = false;
            if (!this.stopped) this.settle();
        });
    }

    private settle(): void {
        clearTimeout(this.timer);
        const { debounce } = this.options;
        const atOnce = this.forced || this.chosen;
        this.chosen = false;
        if (debounce === undefined || atOnce || "disabled" in untracked(() => this.read())) this.update();
        else this.timer = setTimeout(() => this.update(), debounce);
    }

    private update(): void {
        this.send().catch((error: unknown) => this.page.failQuery(this.query.name, error));
    }

    private async send(): Promise<void> {
        const forced = this.forced;
        this.forced = false;
        const read = untracked(() => this.read());
        if ("disabled" in read) {
            this.abandon();
            return;
        }
        if ("error" in read) {
            this.last++;
            this.finish(read);
            return;
        }
        if (!forced && read.text === this.current) return;

        const turn = ++this.last;
        this.current = read.text;
        if (!this.busy) {
            this.busy = true;
            this.status.enter();
        }
        const answer = await this.ask(read.args);
        if (!this.stopped && turn === this.last) this.finish(answer);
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

    private abandon(): void {
        this.last++;
        if (this.busy) this.current = null;
        this.idle();
    }

    private finish(answer: Answer): void {
        if ("error" in answer) {
            this.current = null;
            this.page.failQuery(this.query.name, answer.error);
        }

        startBatch();
        try {
            if (!("error" in answer)) this.data(answer.value);
            else if (answer.error instanceof JavaException) this.status.fail(answer.error);
            this.idle();
        } finally {
            endBatch();
        }
    }

    private idle(): void {
        if (!this.busy) return;

        this.busy = false;
        this.status.leave();
    }

    private read(): Read {
        try {
            if (this.options.enabled?.() === false) return { disabled: true };

            const args = this.query.inputs();
            return { args, text: writeJson(args) };
        } catch (error) {
            return { error };
        }
    }
}
