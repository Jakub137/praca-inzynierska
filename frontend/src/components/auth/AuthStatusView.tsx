"use client";

import Link from "next/link";
import { useEffect, useRef } from "react";
import { AlertCircleIcon } from "@/components/icons/AlertCircleIcon";
import { CheckIcon } from "@/components/icons/CheckIcon";
import { PRIMARY_ACTION } from "@/lib/buttonStyles";
import { FOCUS_RING } from "@/lib/focusRing";

const TONES = {
  success: { Icon: CheckIcon, surface: "bg-success/10 text-success" },
  error: { Icon: AlertCircleIcon, surface: "bg-danger/10 text-danger" },
} as const;

type AuthStatusViewProps = {
  tone: keyof typeof TONES;
  title: string;
  description: string;
  actionHref: string;
  actionLabel: string;
};

export function AuthStatusView({
  tone,
  title,
  description,
  actionHref,
  actionLabel,
}: AuthStatusViewProps) {
  const { Icon, surface } = TONES[tone];
  const headingRef = useRef<HTMLHeadingElement>(null);

  // The form this view replaces held the focus: the heading takes it, so a screen reader announces the change.
  useEffect(() => {
    headingRef.current?.focus();
  }, []);

  return (
    <div className="mt-8">
      <span
        className={`flex size-14 items-center justify-center rounded-full ${surface}`}
      >
        <Icon className="size-7" />
      </span>
      <h1
        ref={headingRef}
        tabIndex={-1}
        className={`mt-6 text-3xl font-semibold text-ink focus-visible:outline-hidden ${FOCUS_RING}`}
      >
        {title}
      </h1>
      <p className="mt-2 text-muted">{description}</p>
      <Link href={actionHref} className={`mt-8 w-full ${PRIMARY_ACTION}`}>
        {actionLabel}
      </Link>
    </div>
  );
}
