import { readFileSync } from "node:fs";
import { join } from "node:path";
import { describe, expect, it } from "vitest";
import { contrastRatio, mixHex } from "@/lib/theme/colorContrast";

// Reads the colour tokens straight from globals.css, so the test cannot drift from the real values.
const STYLESHEET = readFileSync(
  join(process.cwd(), "src/app/globals.css"),
  "utf8",
);

const TEXT_MIN_RATIO = 4.5;
const GRAPHIC_MIN_RATIO = 3;
const TOKEN_COUNT = 29;
const CHART_TOKEN_COUNT = 8;
const PERCENT = 100;
const SHARED_TOKENS = ["brand", "danger-fill", "on-accent"];

type Tokens = Readonly<Record<string, string>>;
type Pair = [foreground: string, background: string];

function readTokens(blockPattern: RegExp): Tokens {
  const block = STYLESHEET.match(blockPattern)?.[1] ?? "";
  const tokens: Record<string, string> = {};
  for (const [, name, value] of block.matchAll(
    /--color-([\w-]+):\s*(#[0-9a-f]{6});/gi,
  )) {
    tokens[name] = value;
  }
  return tokens;
}

const LIGHT: Tokens = {
  ...readTokens(/@theme\s*\{([^}]*)\}/),
  ...readTokens(/@theme static\s*\{([^}]*)\}/),
};
const DARK: Tokens = readTokens(/\[data-theme="dark"\]\s*\{([^}]*)\}/);

// "brand/10>card" is the token brand at 10% opacity drawn over the token card.
function resolve(tokens: Tokens, spec: string): string {
  const [layer = "", backdrop] = spec.split(">");
  const [name = "", percent] = layer.split("/");
  const color = tokens[name];
  if (color === undefined) {
    throw new Error(`Unknown colour token: ${name}`);
  }
  if (backdrop === undefined || percent === undefined) {
    return color;
  }
  return mixHex(color, Number(percent) / PERCENT, resolve(tokens, backdrop));
}

function ratio(tokens: Tokens, foreground: string, background: string): number {
  return contrastRatio(
    resolve(tokens, foreground),
    resolve(tokens, background),
  );
}

// WCAG 1.4.3: text at least 4.5:1.
const TEXT_PAIRS: Pair[] = [
  ["ink", "surface"],
  ["ink", "card"],
  ["ink", "subtle"],
  ["ink", "brand/10>card"],
  ["muted", "surface"],
  ["muted", "card"],
  ["muted", "subtle"],
  ["brand-text", "surface"],
  ["brand-text", "card"],
  ["danger", "surface"],
  ["danger", "card"],
  ["danger-strong", "card"],
  ["danger-strong", "danger/5>card"],
  ["danger-strong", "danger/10>card"],
  ["success", "surface"],
  ["success", "card"],
  ["warning", "surface"],
  ["warning", "card"],
  ["warning", "subtle"],
  ["ai", "ai-surface"],
  ["on-accent", "brand"],
  ["on-accent", "danger-fill"],
  ["card", "ink"],
];

// WCAG 1.4.11: icons, borders, focus rings and chart marks at least 3:1.
// Two tokens are left out on purpose. button-border is the outline of a button
// that also has a text label, so the label identifies the button and WCAG 1.4.11
// does not need the outline (about 3.4:1 on the dark card). disabled is used only
// for inactive controls, which WCAG 1.4.3 and 1.4.11 exempt.
const GRAPHIC_PAIRS: Pair[] = [
  ["brand", "surface"],
  ["brand", "card"],
  ["brand", "track"],
  ["brand-text", "brand/10>card"],
  ["brand-text", "brand/10>subtle"],
  ["input-border", "surface"],
  ["input-border", "card"],
  ["danger", "card"],
  ["danger", "track"],
  ["danger", "danger/10>card"],
  ["success", "card"],
  ["success", "success/10>card"],
  ["warning", "card"],
  ["warning", "track"],
  ...Array.from({ length: CHART_TOKEN_COUNT }, (_, index): Pair => [
    `chart-${index + 1}`,
    "card",
  ]),
];

describe("theme token sets", () => {
  it("reads every colour token of the light theme from globals.css", () => {
    expect(Object.keys(LIGHT)).toHaveLength(TOKEN_COUNT);
  });

  it("gives every light token a dark value and adds no other", () => {
    expect(Object.keys(DARK).sort()).toEqual(Object.keys(LIGHT).sort());
  });

  it("keeps the filled colours and the white text on them the same in both themes", () => {
    for (const name of SHARED_TOKENS) {
      expect(DARK[name]).toBe(LIGHT[name]);
    }
  });
});

describe.each<[string, Tokens]>([
  ["light", LIGHT],
  ["dark", DARK],
])("%s theme contrast", (_theme, tokens) => {
  it.each(TEXT_PAIRS)(
    "text %s on %s is at least 4.5:1",
    (foreground, background) => {
      expect(ratio(tokens, foreground, background)).toBeGreaterThanOrEqual(
        TEXT_MIN_RATIO,
      );
    },
  );

  it.each(GRAPHIC_PAIRS)(
    "graphic %s on %s is at least 3:1",
    (foreground, background) => {
      expect(ratio(tokens, foreground, background)).toBeGreaterThanOrEqual(
        GRAPHIC_MIN_RATIO,
      );
    },
  );
});
