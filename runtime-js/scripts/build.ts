import { build } from "esbuild";
import { createHash } from "node:crypto";
import * as trace_events from "node:trace_events";
import {join} from "node:path";
import {rm, mkdir, writeFile} from "node:fs/promises";

const out = process.argv[2];
if (!out) {
    throw new Error("The build needs the output directory as its first argument");
}

const result = await build({
    entryPoints: ["src/runtime.ts"],
    outfile: "runtime.js",
    bundle: true,
    format: "esm",
    target: "es2022",
    minify: true,
    metafile: true,
    write: false
});

const code = result.outputFiles[0].contents;
const file = `runtime.${createHash("sha256").update(code).digest("hex").slice(0, 8)}.js`;
const exports = [...result.metafile.outputs["runtime.js"].exports].sort();

const dir = join(out, "META-INF", "obsession");
await rm(out, { recursive: true, force: true });
await mkdir(dir, {recursive: true});
await writeFile(join(dir, file), code);
await writeFile(join(dir, "runtime.json"), JSON.stringify({ file, exports }, null, 2) + "\n");