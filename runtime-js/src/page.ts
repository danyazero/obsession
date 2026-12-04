import { StateBlock } from "./state.ts";
import { BoundaryDom } from "./boundary.ts";

export interface HydrationError {
    readonly message: string;
    readonly problems: readonly string[];
}

export class Page {
    readonly state: StateBlock;
    readonly boundaries: BoundaryDom;

    constructor(document: Document, private readonly onError?: (error: HydrationError) => void) {
        this.state = new StateBlock(document, (message, problems) => this.report(message, problems));
        this.boundaries = new BoundaryDom((message, problems) => this.report(message, problems));
    }

    report(message: string, problems: readonly string[]): void {
        console.error([message, ...problems].join("\n  "));
        try {
            this.onError?.({ message, problems });
        } catch (error) {
            console.error("The onError handler failed", error);
        }
    }
}
