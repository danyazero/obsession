const CHOICES = new Set(["click", "change", "submit"]);
const CHOSEN_INPUTS = new Set(["checkbox", "radio", "select-one", "select-multiple"]);

let choosing = false;

export function isChoice(event: Event): boolean {
    if (event.type === "input") return CHOSEN_INPUTS.has((event.target as Partial<HTMLInputElement> | null)?.type ?? "");

    return CHOICES.has(event.type);
}

export function isChoosing(): boolean {
    return choosing;
}

export function during<T>(choice: boolean, run: () => T): T {
    const previous = choosing;
    choosing = choice;
    try {
        return run();
    } finally {
        choosing = previous;
    }
}
