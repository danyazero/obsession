import { JavaException, NUMBER_FORMAT } from "./errors.ts";
import { trim } from "./strings.ts";

const NOT_FINITE = /^[+-]?(?:NaN|Infinity)$/;
const DECIMAL = /^[+-]?(?:[0-9]+\.?[0-9]*|\.[0-9]+)(?:[eE][+-]?[0-9]+)?[fFdD]?$/;

export function parseByte(text: string | null): number {
    return inRange(text, -128, 127);
}

export function parseShort(text: string | null): number {
    return inRange(text, -32768, 32767);
}

export function parseInt(text: string | null): number {
    return whole(text, -2147483648n, 2147483647n);
}

export function parseLong(text: string | null): number {
    return whole(text, -9223372036854775808n, 9223372036854775807n);
}

export function parseFloat(text: string): number {
    return Math.fround(parseDouble(text));
}

export function parseDouble(text: string): number {
    const trimmed = trim(text);
    if (trimmed === "") throw new JavaException("empty String", NUMBER_FORMAT);
    if (NOT_FINITE.test(trimmed)) return Number(trimmed);
    if (!DECIMAL.test(trimmed)) throw notANumber(text);

    return Number(trimmed.replace(/[fFdD]$/, ""));
}

function inRange(text: string | null, min: number, max: number): number {
    const value = parseInt(text);
    if (value < min || value > max) {
        throw new JavaException(`Value out of range. Value:"${text}" Radix:10`, NUMBER_FORMAT);
    }

    return value;
}

function whole(text: string | null, min: bigint, max: bigint): number {
    if (text === null) throw new JavaException("Cannot parse null string", NUMBER_FORMAT);

    const sign = text.startsWith("-") || text.startsWith("+") ? text[0] : "";
    const digits = text.slice(sign.length).split("").map(asciiDigit).join("");
    if (!/^[0-9]+$/.test(digits)) throw notANumber(text);

    const value = BigInt(sign + digits);
    if (value < min || value > max) throw notANumber(text);

    return Number(value);
}

function asciiDigit(unit: string): string {
    const code = unit.charCodeAt(0);
    if (code < 0x80 || !isDigit(code)) return unit;

    let zero = code;
    while (isDigit(zero - 1)) zero--;

    return String(code - zero);
}

function isDigit(code: number): boolean {
    return /^\p{Nd}$/u.test(String.fromCharCode(code));
}

function notANumber(text: string): JavaException {
    return new JavaException(`For input string: "${text}"`, NUMBER_FORMAT);
}
