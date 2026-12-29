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

export interface Constants {
    constant<T>(key: string): T;
}

interface Block {
    readonly c?: Readonly<Record<string, unknown>>;
    readonly [ref: number]: StateRecord | undefined;
}

export class StateBlock implements Constants {
    private parsed: Block | null | undefined;

    constructor(private readonly document: Document, private readonly report: (message: string, problems: readonly string[]) => void) {}

    record(ref: number): StateRecord | null | undefined {
        const block = this.block();

        return block === null ? null : block[ref];
    }

    constant<T>(key: string): T {
        const constants = this.block()?.c;
        if (constants === undefined || !(key in constants)) {
            throw new Error(`The state block has no constant '${key}'`);
        }

        return constants[key] as T;
    }

    private block(): Block | null {
        if (this.parsed === undefined) {
            this.parsed = this.parse();
        }

        return this.parsed;
    }

    private parse(): Block | null {
        const block = this.document.getElementById("o:state");
        if (block === null) return {};

        try {
            const records = parseJson(block.textContent ?? "");
            if (typeof records !== "object" || records === null || Array.isArray(records)) {
                throw new Error("The state block is not a JSON object");
            }
            return records as Block;
        } catch (e) {
            this.report("The units with state stay static, because the state block is not valid", [String(e)]);
            return null;
        }
    }
}

export function getters(values: Props): Props {
    return Object.fromEntries(Object.entries(values).map(([name, value]) => [name, () => value]));
}
