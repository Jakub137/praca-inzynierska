import { readdirSync, readFileSync } from "node:fs";
import { join } from "node:path";
import { describe, expect, it } from "vitest";

// Source-level guards for keyboard accessibility (WCAG 2.1.1, 2.4.3, 2.4.7).
// jsdom has no layout and no real focus ring, so the rendered result is checked by hand.
const SOURCE_ROOT = join(process.cwd(), "src");
const TEST_FILE = /\.test\.tsx?$/;
const MIN_SOURCE_FILES = 50;

const OUTLINE_REMOVED = /(?<![\w-])outline-(?:none|0)(?![\w-])/;
const POSITIVE_TAB_INDEX = /tabIndex=\{?\s*[1-9]/;
const CLICKABLE_NON_INTERACTIVE =
  /<(?:div|span|li|tr|td|p|section|article)\b[^>]*\sonClick=/;
// Reordering with CSS would make the Tab order differ from the visual order.
const VISUAL_REORDER =
  /(?<![\w-])(?:flex-(?:row|col)-reverse|order-(?:first|last|none|\d|\[))/;
const NATIVE_INTERACTIVE =
  /<(?:button|a|select|input|textarea|summary)\b|<Link\b/;
const FOCUS_STYLE =
  /FOCUS_RING|PRIMARY_ACTION|SECONDARY_ACTION|AUTH_SUBMIT_BUTTON|AUTH_TEXT_LINK|focus-visible:ring-2/;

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

describe("keyboard accessibility of the source code", () => {
  it("scans the application sources", () => {
    expect(sources.size).toBeGreaterThan(MIN_SOURCE_FILES);
  });

  it("never removes the focus outline", () => {
    expect(filesMatching(OUTLINE_REMOVED)).toEqual([]);
  });

  it("never sets a positive tabindex", () => {
    expect(filesMatching(POSITIVE_TAB_INDEX)).toEqual([]);
  });

  it("never puts a click handler on a non-interactive element", () => {
    expect(filesMatching(CLICKABLE_NON_INTERACTIVE)).toEqual([]);
  });

  it("keeps the visual order equal to the DOM order", () => {
    expect(filesMatching(VISUAL_REORDER)).toEqual([]);
  });

  it("gives every file with a native interactive element a focus style", () => {
    const withoutFocusStyle = filesMatching(NATIVE_INTERACTIVE).filter(
      (file) => !FOCUS_STYLE.test(sources.get(file) ?? ""),
    );

    expect(withoutFocusStyle).toEqual([]);
  });
});
