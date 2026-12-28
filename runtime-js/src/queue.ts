import { during, isChoosing } from "./choice.ts";
import { JavaException } from "./errors.ts";
import type { Page } from "./page.ts";
import { HandlerStatus } from "./status.ts";

export interface Queued {
    <A extends unknown[]>(status: HandlerStatus | null, handler: (...args: A) => Promise<unknown>): (...args: A) => Promise<void>;

    status(handler: string): HandlerStatus;
}

export class Queue {
    private tail: Promise<unknown> = Promise.resolve();
    private stopped = false;

    run(handler: () => Promise<unknown>): Promise<unknown> {
        const turn = this.tail.then(() => this.stopped ? undefined : handler());
        this.tail = turn.catch(() => {});

        return turn;
    }

    stop(): void {
        this.stopped = true;
    }
}

export function queued(queue: Queue, page: Page): Queued {
    const statuses = new Map<string, HandlerStatus>();
    const status = (handler: string) => {
        let found = statuses.get(handler);
        if (found === undefined) {
            found = new HandlerStatus(handler);
            statuses.set(handler, found);
        }
        return found;
    };

    const call = <A extends unknown[]>(status: HandlerStatus | null, handler: (...args: A) => Promise<unknown>) =>
        (...args: A): Promise<void> => {
            const choice = isChoosing();
            status?.enter();
            return queue.run(() => {
                status?.clear();
                return during(choice, () => handler(...args));
            })
                .then(() => {}, (error: unknown) => {
                    if (error instanceof JavaException) status?.fail(error);
                    page.fail(status?.handler ?? null, error);
                })
                .finally(() => status?.leave());
        };

    return Object.assign(call, { status });
}
