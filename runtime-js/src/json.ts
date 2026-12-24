const TAG = "$double";
const NON_FINITE: readonly unknown[] = ["NaN", "Infinity", "-Infinity"];

export function parseJson(text: string): unknown {
    if (!text.includes(`"${TAG}"`)) return JSON.parse(text);

    return JSON.parse(text, (_, value) => isNonFinite(value) ? Number(value[TAG]) : value);
}

export function writeJson(value: unknown): string {
    return JSON.stringify(value, (_, item) => typeof item === "number" && !Number.isFinite(item) ? String(item) : item);
}

function isNonFinite(value: unknown): value is { readonly [TAG]: string } {
    return typeof value === "object" && value !== null && TAG in value
        && NON_FINITE.includes(value[TAG]) && Object.keys(value).length === 1;
}
