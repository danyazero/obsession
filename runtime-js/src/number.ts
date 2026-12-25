import { ARITHMETIC, JavaException } from "./errors.ts";

export function formatDouble(value: number | null): string {
    if (value === null) return "null";

    const size = Math.abs(value);
    if (size >= 1e-3 && size < 1e7) {
        const text = String(value);

        return text.includes(".") ? text : text + ".0";
    }

    if (Number.isNaN(value)) return "NaN";
    if (value === Infinity) return "Infinity";
    if (value === -Infinity) return "-Infinity";

    const sign = value < 0 || Object.is(value, -0) ? "-" : "";
    if (value === 0) return sign + "0.0";

    const [digits, exponent] = shortest(Math.abs(value));

    return sign + (exponent >= -3 && exponent < 7 ? plain(digits, exponent) : scientific(digits, exponent));
}

export function formatFloat(value: number | null): string {
    if (value === null) return "null";

    const float = Math.fround(value);
    if (float === 0 || !Number.isFinite(float)) return formatDouble(float);

    const [digits, exponent] = shortestFloat(Math.abs(float));
    const text = exponent >= -3 && exponent < 7 ? plain(digits, exponent) : scientific(digits, exponent);

    return float < 0 ? "-" + text : text;
}

function shortestFloat(value: number): [string, number] {
    for (let length = 2; length < 9; length++) {
        const nearest = halfEven(value, length);
        if (Math.fround(Number(nearest)) === value) return decimal(nearest);

        const other = neighbour(nearest, Number(nearest) < value ? 1 : -1);
        if (Math.fround(Number(other)) === value) return decimal(other);
    }

    return decimal(value.toExponential(8));
}

function halfEven(value: number, length: number): string {
    const nearest = value.toExponential(length - 1);
    const longer = value.toExponential(length);
    const isTie = longer.split("e")[0].endsWith("5") && Number(longer) === value && isHalfway(value, length);

    return isTie && Number(nearest.split("e")[0].slice(-1)) % 2 !== 0 ? neighbour(nearest, -1) : nearest;
}

function isHalfway(value: number, length: number): boolean {
    const exact = value.toExponential(100).split("e")[0].replace(".", "");

    return /^50*$/.test(exact.slice(length));
}

function neighbour(text: string, direction: number): string {
    const [mantissa, power] = text.split("e");
    const units = Number(mantissa.replace(".", ""));
    const scale = Number(power) - (mantissa.length - 2);
    const isLowestOfDecade = direction < 0 && units === 10 ** (mantissa.length - 2);

    return isLowestOfDecade ? `${units * 10 - 1}e${scale - 1}` : `${units + direction}e${scale}`;
}

function shortest(value: number): [string, number] {
    const shortest = decimal(value.toString());
    if (shortest[0].length > 1) return shortest;

    const twoDigits = value.toExponential(1);

    return Number(twoDigits) === value ? decimal(twoDigits) : shortest;
}

function decimal(text: string): [string, number] {
    const [mantissa, power = "0"] = text.split("e");
    const point = mantissa.indexOf(".");
    const whole = point < 0 ? mantissa : mantissa.slice(0, point);
    const all = point < 0 ? mantissa : whole + mantissa.slice(point + 1);
    const leadingZeros = all.length - all.replace(/^0+/, "").length;
    const digits = all.slice(leadingZeros).replace(/0+$/, "");

    return [digits, Number(power) + whole.length - 1 - leadingZeros];
}

function plain(digits: string, exponent: number): string {
    if (exponent < 0) return "0." + "0".repeat(-exponent - 1) + digits;

    const whole = digits.padEnd(exponent + 1, "0");

    return whole.slice(0, exponent + 1) + "." + (whole.slice(exponent + 1) || "0");
}

function scientific(digits: string, exponent: number): string {
    return digits[0] + "." + (digits.slice(1) || "0") + "E" + exponent;
}

export function intDivide(dividend: number, divisor: number): number {
    if (divisor === 0) throw new JavaException("/ by zero", ARITHMETIC);

    const quotient = Math.trunc(dividend / divisor);

    return quotient === 0 ? 0 : quotient;
}

export function intRemainder(dividend: number, divisor: number): number {
    if (divisor === 0) throw new JavaException("/ by zero", ARITHMETIC);

    const remainder = dividend % divisor;

    return remainder === 0 ? 0 : remainder;
}

export function toInt(value: number): number {
    return truncated(value, -2147483648, 2147483647);
}

export function toLong(value: number): number {
    return truncated(value, -(2 ** 63), 2 ** 63);
}

function truncated(value: number, min: number, max: number): number {
    if (Number.isNaN(value)) return 0;

    const whole = Math.trunc(Math.min(Math.max(value, min), max));

    return whole === 0 ? 0 : whole;
}
