"use client";

import { usePathname } from "next/navigation";
import { useId } from "react";
import { BellIcon } from "@/components/icons/BellIcon";
import { NotificationsPanel } from "@/components/notifications/NotificationsPanel";
import { useNotifications } from "@/hooks/useNotifications";
import { usePopoverDisclosure } from "@/hooks/usePopoverDisclosure";
import { FOCUS_RING } from "@/lib/focusRing";
import { formatNotificationsCount } from "@/lib/notifications/presentation";

const MAX_BADGE_COUNT = 9;

export function NotificationsBell() {
  const pathname = usePathname();
  const { state, refresh } = useNotifications(pathname);
  const { isOpen, toggle, close, containerRef, triggerRef } =
    usePopoverDisclosure();
  const panelId = useId();
  const countId = useId();

  if (state.status === "idle") {
    return null;
  }
  const count = state.status === "ready" ? state.notifications.length : 0;

  function handleToggle() {
    if (!isOpen) {
      refresh();
    }
    toggle();
  }

  return (
    <div ref={containerRef} className="relative">
      <button
        ref={triggerRef}
        type="button"
        aria-label="Powiadomienia"
        aria-describedby={count > 0 ? countId : undefined}
        aria-expanded={isOpen}
        aria-controls={panelId}
        onClick={handleToggle}
        className={`relative flex size-11 items-center justify-center rounded-lg border border-button-border bg-card text-ink hover:bg-subtle ${FOCUS_RING}`}
      >
        <BellIcon className="size-5" />
        {count > 0 && (
          <span
            aria-hidden="true"
            className="absolute -top-1.5 -right-1.5 flex h-5 min-w-5 items-center justify-center rounded-full bg-danger-fill px-1 text-xs font-semibold text-on-accent"
          >
            {count > MAX_BADGE_COUNT ? `${MAX_BADGE_COUNT}+` : count}
          </span>
        )}
      </button>
      {count > 0 && (
        <span id={countId} hidden>
          {formatNotificationsCount(count)}
        </span>
      )}
      <NotificationsPanel
        id={panelId}
        isOpen={isOpen}
        state={state}
        onSelect={close}
      />
    </div>
  );
}
