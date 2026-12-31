export class JavaException extends Error {
    readonly types: readonly string[];
    readonly details: unknown;

    constructor(message: string | null, types: readonly string[], details?: unknown) {
        super(message ?? undefined);
        this.message = message as string;
        this.name = "JavaException";
        this.types = Object.freeze([...types]);
        this.details = details;
    }
}

export const NULL_POINTER = Object.freeze([
    "java.lang.NullPointerException",
    "java.lang.RuntimeException",
    "java.lang.Exception",
    "java.lang.Throwable",
]);

export const ARITHMETIC = Object.freeze([
    "java.lang.ArithmeticException",
    "java.lang.RuntimeException",
    "java.lang.Exception",
    "java.lang.Throwable",
]);

export const STRING_INDEX_OUT_OF_BOUNDS = Object.freeze([
    "java.lang.StringIndexOutOfBoundsException",
    "java.lang.IndexOutOfBoundsException",
    "java.lang.RuntimeException",
    "java.lang.Exception",
    "java.lang.Throwable",
]);

export const NUMBER_FORMAT = Object.freeze([
    "java.lang.NumberFormatException",
    "java.lang.IllegalArgumentException",
    "java.lang.RuntimeException",
    "java.lang.Exception",
    "java.lang.Throwable",
]);

export function nonNull<T>(value: T | null | undefined): T {
    if (value === null || value === undefined) throw new JavaException("The value is null", NULL_POINTER);
    return value;
}

export function caught(error: unknown, types: readonly string[]): boolean {
    return error instanceof JavaException && types.some(type => error.types.includes(type));
}
