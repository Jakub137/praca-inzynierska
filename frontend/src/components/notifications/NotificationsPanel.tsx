import { BellIcon } from "@/components/icons/BellIcon";
import { NotificationItem } from "@/components/notifications/NotificationItem";
import { EmptyState } from "@/components/ui/EmptyState";
import type { NotificationsState } from "@/hooks/useNotifications";

type NotificationsPanelProps = {
  id: string;
  isOpen: boolean;
  state: NotificationsState;
  onSelect: () => void;
};

function PanelBody({
  state,
  onSelect,
}: Pick<NotificationsPanelProps, "state" | "onSelect">) {
  switch (state.status) {
    case "idle":
    case "loading":
      return (
        <p role="status" className="px-4 py-6 text-sm text-muted">
          Ładowanie powiadomień…
        </p>
      );
    case "error":
      return (
        <p role="alert" className="px-4 py-6 text-sm text-ink">
          Nie udało się pobrać powiadomień. Zamknij i otwórz listę, aby
          spróbować ponownie.
        </p>
      );
    case "ready":
      if (state.notifications.length === 0) {
        return (
          <EmptyState
            icon={<BellIcon />}
            title="Brak nowych powiadomień"
            description="Tu pojawią się alerty limitów i przypomnienia o płatnościach."
          />
        );
      }
      return (
        <ul className="divide-y divide-line">
          {state.notifications.map((notification) => (
            <NotificationItem
              key={`${notification.type}-${notification.relatedId}`}
              notification={notification}
              today={state.today}
              onSelect={onSelect}
            />
          ))}
        </ul>
      );
  }
}

export function NotificationsPanel({
  id,
  isOpen,
  state,
  onSelect,
}: NotificationsPanelProps) {
  const count = state.status === "ready" ? state.notifications.length : 0;

  return (
    <div
      id={id}
      hidden={!isOpen}
      className="absolute top-full right-0 z-30 mt-2 max-h-[70vh] w-95 max-w-[calc(100vw-1rem)] overflow-y-auto rounded-xl border border-line bg-card shadow-lg"
    >
      <div className="flex items-center gap-2 border-b border-line px-4 py-3">
        <h2 className="text-sm font-semibold text-ink">Powiadomienia</h2>
        {count > 0 && (
          <span
            aria-hidden="true"
            className="flex h-5 min-w-5 items-center justify-center rounded-full bg-danger-fill px-1 text-xs font-semibold text-on-accent"
          >
            {count}
          </span>
        )}
      </div>
      <PanelBody state={state} onSelect={onSelect} />
    </div>
  );
}
