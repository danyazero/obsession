import type { State } from "./descriptor.ts";
import { parseJson } from "./json.ts";

export type Props = Record<string, any>;

export interface SavedError {
    readonly message: string | null;
    readonly types: readonly string[];
    readonly details?: unknown;
}

export type SavedQuery = { readonly value: unknown } | { readonly error: SavedError };

export interface StateRecord {
    readonly s?: State;
    readonly p?: Props;
    readonly q?: Readonly<Record<string, SavedQuery>>;
}

export class StateBlock {
    private records: Record<string, StateRecord> | null | undefined;

    constructor(private readonly document: Document, private readonly report: (message: string, problems: readonly string[]) => void) {}

    record(ref: number): StateRecord | null | undefined {
        if (this.records === undefined) {
            this.records = this.parse();
        }

        return this.records === null ? null : this.records[ref];
    }

    private parse(): Record<string, StateRecord> | null {
        const block = this.document.getElementById("o:state");
        if (block === null) return {};

        try {
            const records = parseJson(block.textContent ?? "");
            if (typeof records !== "object" || records === null || Array.isArray(records)) {
                throw new Error("The state block is not a JSON object");
            }
            return records as Record<string, StateRecord>;
        } catch (e) {
            this.report("The units with state stay static, because the state block is not valid", [String(e)]);
            return null;
        }
    }
}

export function getters(values: Props): Props {
    return Object.fromEntries(Object.entries(values).map(([name, value]) => [name, () => value]));
}
