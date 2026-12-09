export class JavaException extends Error {
    readonly types: readonly string[];
    readonly details: unknown;

    constructor(message: string, types: readonly string[], details?: unknown) {
        super(message);
        this.name = "JavaException";
        this.types = Object.freeze([...types]);
        this.details = details;
    }
}

export function caught(error: unknown, types: readonly string[]): boolean {
    return error instanceof JavaException && types.some(type => error.types.includes(type));
}
