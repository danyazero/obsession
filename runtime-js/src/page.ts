import { StateBlock } from "./state.ts";
import { BoundaryDom } from "./boundary.ts";

export interface HydrationError {
    readonly kind: "hydration";
    readonly message: string;
    readonly problems: readonly string[];
}

export interface HandlerError {
    readonly kind: "handler";
    readonly handler: string | null;
    readonly error: unknown;
}

export interface QueryError {
    readonly kind: "query";
    readonly query: string;
    readonly error: unknown;
}

export interface WidgetError {
    readonly kind: "widget";
    readonly widget: string;
    readonly error: unknown;
}

export type PageError = HydrationError | HandlerError | QueryError | WidgetError;

export class Page {
    readonly state: StateBlock;
    readonly boundaries: BoundaryDom;

    constructor(document: Document, private readonly onError?: (error: PageError) => void) {
        this.state = new StateBlock(document, (message, problems) => this.report(message, problems));
        this.boundaries = new BoundaryDom((message, problems) => this.report(message, problems));
    }

    report(message: string, problems: readonly string[]): void {
        console.error([message, ...problems].join("\n  "));
        this.send({ kind: "hydration", message, problems });
    }

    fail(handler: string | null, error: unknown): void {
        console.error(`The handler ${handler ?? "(lambda)"} failed`, error);
        this.send({ kind: "handler", handler, error });
    }

    failQuery(query: string, error: unknown): void {
        console.error(`The query ${query} failed`, error);
        this.send({ kind: "query", query, error });
    }

    failWidget(widget: string, error: unknown): void {
        console.error(`The widget ${widget} failed`, error);
        this.send({ kind: "widget", widget, error });
    }

    private send(error: PageError): void {
        try {
            this.onError?.(error);
        } catch (failure) {
            console.error("The onError handler failed", failure);
        }
    }
}
