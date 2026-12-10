const HEX_COLOR = /^#[0-9a-f]{6}$/i;
const CHANNEL_MAX = 255;
const LUMINANCE_WEIGHTS = [0.2126, 0.7152, 0.0722] as const;
const LUMINANCE_OFFSET = 0.05;

type Rgb = readonly [number, number, number];

function parseHex(hex: string): Rgb {
  if (!HEX_COLOR.test(hex)) {
    throw new Error(`Not a #rrggbb colour: ${hex}`);
  }
  return [
    Number.parseInt(hex.slice(1, 3), 16),
    Number.parseInt(hex.slice(3, 5), 16),
    Number.parseInt(hex.slice(5, 7), 16),
  ];
}

function toHex(channels: Rgb): string {
  const digits = channels.map((channel) =>
    channel.toString(16).padStart(2, "0"),
  );
  return `#${digits.join("")}`;
}

function toLinear(channel: number): number {
  const value = channel / CHANNEL_MAX;
  return value <= 0.04045 ? value / 12.92 : ((value + 0.055) / 1.055) ** 2.4;
}

function mixChannel(front: number, back: number, alpha: number): number {
  return Math.round(alpha * front + (1 - alpha) * back);
}

// WCAG 2.1 relative luminance of a #rrggbb colour.
export function relativeLuminance(hex: string): number {
  const [red, green, blue] = parseHex(hex);
  return (
    LUMINANCE_WEIGHTS[0] * toLinear(red) +
    LUMINANCE_WEIGHTS[1] * toLinear(green) +
    LUMINANCE_WEIGHTS[2] * toLinear(blue)
  );
}

export function contrastRatio(first: string, second: string): number {
  const firstLuminance = relativeLuminance(first);
  const secondLuminance = relativeLuminance(second);
  const lighter = Math.max(firstLuminance, secondLuminance);
  const darker = Math.min(firstLuminance, secondLuminance);
  return (lighter + LUMINANCE_OFFSET) / (darker + LUMINANCE_OFFSET);
}

// The colour a fill with the given opacity (0-1) shows when drawn over a background.
export function mixHex(
  foreground: string,
  alpha: number,
  background: string,
): string {
  const front = parseHex(foreground);
  const back = parseHex(background);
  const mixed: Rgb = [
    mixChannel(front[0], back[0], alpha),
    mixChannel(front[1], back[1], alpha),
    mixChannel(front[2], back[2], alpha),
  ];
  return toHex(mixed);
}
