import { JavaException, STRING_INDEX_OUT_OF_BOUNDS } from "./errors.ts";

export function trim(value: string): string {
    let start = 0;
    let end = value.length;
    while (start < end && value.charCodeAt(start) <= 0x20) start++;
    while (end > start && value.charCodeAt(end - 1) <= 0x20) end--;

    return value.slice(start, end);
}

export function strip(value: string): string {
    let start = 0;
    let end = value.length;
    while (start < end && isWhitespace(value.charCodeAt(start))) start++;
    while (end > start && isWhitespace(value.charCodeAt(end - 1))) end--;

    return value.slice(start, end);
}

export function isBlank(value: string): boolean {
    for (let i = 0; i < value.length; i++) {
        if (!isWhitespace(value.charCodeAt(i))) return false;
    }

    return true;
}

export function equalsIgnoreCase(value: string, other: string | null): boolean {
    if (value === other) return true;
    if (other === null || value.length !== other.length) return false;

    for (let i = 0; i < value.length; i++) {
        const code = value.charCodeAt(i);
        const otherCode = other.charCodeAt(i);
        if (code === otherCode) continue;
        if ((code | otherCode) >= 0x80) return equalCodePoints(value, other, startOfCodePoint(value, i));

        const lower = code | 0x20;
        if (lower !== (otherCode | 0x20) || lower < 0x61 || lower > 0x7a) return false;
    }

    return true;
}

function startOfCodePoint(value: string, index: number): number {
    return index > 0 && (value.charCodeAt(index - 1) & 0xfc00) === 0xd800 ? index - 1 : index;
}

function equalCodePoints(value: string, other: string, start: number): boolean {
    for (let i = start; i < value.length;) {
        const code = value.codePointAt(i)!;
        const otherCode = other.codePointAt(i)!;
        if (code !== otherCode) {
            const upper = upperCase(code);
            const otherUpper = upperCase(otherCode);
            if (upper !== otherUpper && lowerCase(upper) !== lowerCase(otherUpper)) return false;
        }
        i += code > 0xffff ? 2 : 1;
    }

    return true;
}

function isWhitespace(code: number): boolean {
    return (code >= 0x09 && code <= 0x0d) || (code >= 0x1c && code <= 0x20)
        || code === 0x1680 || (code >= 0x2000 && code <= 0x200a && code !== 0x2007)
        || code === 0x2028 || code === 0x2029 || code === 0x205f || code === 0x3000;
}

function upperCase(code: number): number {
    if (code >= 0x1f80 && code <= 0x1faf && (code & 0x0f) < 8) return code + 8;
    if (code === 0x1fb3 || code === 0x1fc3 || code === 0x1ff3) return code + 9;

    return single(String.fromCodePoint(code).toUpperCase(), code);
}

function lowerCase(code: number): number {
    if (code === 0x130) return 0x69;

    return single(String.fromCodePoint(code).toLowerCase(), code);
}

function single(text: string, code: number): number {
    const first = text.codePointAt(0)!;

    return text.length === (first > 0xffff ? 2 : 1) ? first : code;
}

export function substring(value: string, begin: number, end: number = value.length): string {
    if (begin < 0 || begin > end || end > value.length) {
        throw new JavaException(`Range [${begin}, ${end}) out of bounds for length ${value.length}`, STRING_INDEX_OUT_OF_BOUNDS);
    }

    return value.substring(begin, end);
}
