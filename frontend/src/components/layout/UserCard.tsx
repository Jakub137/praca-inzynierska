"use client";

import { type RefObject, useRef, useState } from "react";
import { SettingsDialog } from "@/components/settings/SettingsDialog";
import { useAuth } from "@/hooks/useAuth";
import type { AuthStatus } from "@/lib/auth/authContext";
import { FOCUS_RING } from "@/lib/focusRing";
import { getFullName, getInitials } from "@/lib/format/userName";
import type { AuthUserResponse } from "@/types/api";

type ProfileSummaryProps = {
  status: AuthStatus;
  user: AuthUserResponse | undefined;
  buttonRef: RefObject<HTMLButtonElement | null>;
  onOpenSettings: () => void;
};

function ProfileSummary({
  status,
  user,
  buttonRef,
  onOpenSettings,
}: ProfileSummaryProps) {
  if (user !== undefined) {
    const fullName = getFullName(user.firstName, user.lastName);

    // The name stays inside the accessible name (WCAG 2.5.3 Label in Name).
    return (
      <button
        ref={buttonRef}
        type="button"
        aria-haspopup="dialog"
        aria-label={`Ustawienia konta, ${fullName}`}
        onClick={onOpenSettings}
        className={`flex min-h-11 w-full items-center gap-3 rounded-lg px-3 text-left hover:bg-slate-100 ${FOCUS_RING}`}
      >
        <span
          aria-hidden="true"
          className="flex size-10 shrink-0 items-center justify-center rounded-full bg-brand/10 text-sm font-semibold text-ink"
        >
          {getInitials(user.firstName, user.lastName)}
        </span>
        <span
          title={fullName}
          className="truncate text-sm font-medium text-ink"
        >
          {fullName}
        </span>
      </button>
    );
  }
  if (status === "loading") {
    return (
      <div
        aria-hidden="true"
        className="h-11 animate-pulse rounded-lg bg-line"
      />
    );
  }
  return null;
}

export function UserCard() {
  const { status, user, logout } = useAuth();
  const [isSettingsOpen, setIsSettingsOpen] = useState(false);
  const profileButtonRef = useRef<HTMLButtonElement>(null);

  return (
    <div className="flex flex-col gap-2 border-t border-line pt-4">
      <ProfileSummary
        status={status}
        user={user}
        buttonRef={profileButtonRef}
        onOpenSettings={() => setIsSettingsOpen(true)}
      />
      <button
        type="button"
        onClick={logout}
        className={`min-h-11 rounded-lg px-3 text-left text-sm font-medium text-danger hover:underline ${FOCUS_RING}`}
      >
        Wyloguj się
      </button>
      {isSettingsOpen && user !== undefined && (
        <SettingsDialog
          user={user}
          onClose={() => setIsSettingsOpen(false)}
          returnFocusRef={profileButtonRef}
        />
      )}
    </div>
  );
}
