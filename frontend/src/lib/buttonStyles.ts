import { FOCUS_RING } from "@/lib/focusRing";

export const PRIMARY_ACTION = `inline-flex min-h-11 items-center justify-center rounded-lg bg-brand px-4 text-sm font-medium text-white hover:underline ${FOCUS_RING}`;

export const SECONDARY_ACTION = `min-h-11 rounded-lg border border-slate-300 px-4 text-sm font-medium text-ink hover:bg-slate-100 ${FOCUS_RING}`;

// Submit button and text link of the password reset pages.
export const AUTH_SUBMIT_BUTTON = `h-11 w-full rounded-lg bg-brand px-4 text-base font-semibold text-white hover:brightness-90 disabled:cursor-not-allowed disabled:opacity-60 focus-visible:outline-hidden ${FOCUS_RING}`;

export const AUTH_TEXT_LINK = `font-semibold text-brand underline focus-visible:outline-hidden ${FOCUS_RING}`;
