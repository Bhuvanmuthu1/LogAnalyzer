import { cp, mkdir, rm } from "node:fs/promises";
import path from "node:path";
import { fileURLToPath } from "node:url";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const projectRoot = path.resolve(__dirname, "..");
const sourceDir = path.join(projectRoot, "webapp");
const distDir = path.join(projectRoot, "dist");

await rm(distDir, { recursive: true, force: true });
await mkdir(distDir, { recursive: true });

await cp(path.join(sourceDir, "index.html"), path.join(distDir, "index.html"));
await cp(path.join(sourceDir, "assets"), path.join(distDir, "assets"), { recursive: true });

console.log(`Prepared Netlify publish directory at ${distDir}`);
