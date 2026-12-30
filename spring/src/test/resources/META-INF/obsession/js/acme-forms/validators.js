import { filled } from "./rules/filled.js";

export const valid = value => filled(value);

export const ready = value => value.trim() !== "";

export const check = (value, isEnough, onResult) => {
  setTimeout(() => onResult(isEnough(value.length) ? "long" : "short"), 20);
};
