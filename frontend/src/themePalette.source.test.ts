import { readdirSync, readFileSync } from "node:fs";
import { join } from "node:path";
import { describe, expect, it } from "vitest";

// Source-level guard for the dark theme: colours come from the tokens in globals.css,
// never from the built-in Tailwind palette, so every colour has a dark twin.
const SOURCE_ROOT = join(process.cwd(), "src");
const TEST_FILE = /\.test\.tsx?$/;
const MIN_SOURCE_FILES = 50;

const UTILITIES =
  "bg|text|border|ring|divide|fill|stroke|from|to|via|outline|decoration|accent|caret|placeholder|shadow";
const PALETTE_COLOURS =
  "slate|gray|zinc|neutral|stone|red|orange|amber|yellow|lime|green|emerald|teal|cyan|sky|blue|indigo|violet|purple|fuchsia|pink|rose";

// bg-slate-100, hover:text-red-700, file:bg-slate-100, text-white, bg-white/10 ...
const PALETTE_CLASS = new RegExp(
  `(?<![\\w-])(?:${UTILITIES})-(?:(?:${PALETTE_COLOURS})-\\d{2,3}|white|black)(?![\\w-])`,
);
// <svg stroke="white"> and similar fixed paint attributes.
const FIXED_SVG_PAINT = /(?:fill|stroke)="(?:white|black|#[0-9a-f]{3,8})"/i;

function readSources(): ReadonlyMap<string, string> {
  const entries = readdirSync(SOURCE_ROOT, {
    recursive: true,
    encoding: "utf8",
  });
  const files = entries.filter(
    (entry) =>
      /\.tsx?$/.test(entry) &&
      !TEST_FILE.test(entry) &&
      !entry.startsWith("test-utils/"),
  );
  return new Map(
    files.map((file): [string, string] => [
      file,
      readFileSync(join(SOURCE_ROOT, file), "utf8"),
    ]),
  );
}

const sources = readSources();

function filesMatching(pattern: RegExp): string[] {
  return [...sources]
    .filter(([, code]) => pattern.test(code))
    .map(([file]) => file)
    .sort();
}

describe("colours of the source code", () => {
  it("scans the application sources", () => {
    expect(sources.size).toBeGreaterThan(MIN_SOURCE_FILES);
  });

  it("uses no class from the built-in Tailwind palette", () => {
    expect(filesMatching(PALETTE_CLASS)).toEqual([]);
  });

  it("paints no SVG element with a fixed colour", () => {
    expect(filesMatching(FIXED_SVG_PAINT)).toEqual([]);
  });
});
