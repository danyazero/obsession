export type Queued = <A extends unknown[]>(handler: (...args: A) => Promise<unknown>) => (...args: A) => Promise<unknown>;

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
