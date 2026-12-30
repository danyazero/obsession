import { filled } from "./rules/filled.js";

export const valid = value => filled(value);

export const ready = value => value.trim() !== "";
