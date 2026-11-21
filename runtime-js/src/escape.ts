
const HEX = "0123456789abcdef";

export function escapeText(value: string): string {
    return value.replace(/[&<]/g, c => (c === "&" ? "&amp;" : "&lt;"))
}

export function escapeKey(key: string) {
    let out = "";
    for (let i = 0; i < key.length; i++) {
        const c = key.charCodeAt(i);
        out += isSafeInKey(c)
            ? key[i]
            : "~" + HEX[(c >> 12) & 0xf] + HEX[(c >> 8) & 0xf] + HEX[(c >> 4) & 0xf] + HEX[c & 0xf];
    }

    return out;
}

export class Keys {
    private readonly seen = new Map<string, number>();

    next(key: unknown): string {
        const escaped = escapeKey(String(key));
        const repeat = this.seen.get(escaped) ?? 0;
        this.seen.set(escaped, repeat + 1);

        return repeat > 0 ? escaped + "-" + repeat : escaped;
    }
}

function isSafeInKey(c: number) {
    return (c >= 0x61 && c <= 0x7a)
        || (c >= 0x41 && c <= 0x5a)
        || (c >= 0x30 && c <= 0x39)
        || c === 0x5f || c === 0x2e  || c === 0x3a;
}
