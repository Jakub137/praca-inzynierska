import Link from "next/link";
import { AlertCircleIcon } from "@/components/icons/AlertCircleIcon";
import { RepeatIcon } from "@/components/icons/RepeatIcon";
import { FOCUS_RING } from "@/lib/focusRing";
import {
  type NotificationTone,
  formatNotificationDate,
  getNotificationHref,
  getNotificationTone,
} from "@/lib/notifications/presentation";
import type { NotificationResponse } from "@/types/api";

// danger-strong instead of danger: danger text on a tinted background is below 4.5:1 in the light theme.
const TONE_TEXT: Record<NotificationTone, string> = {
  danger: "text-danger-strong",
  warning: "text-warning",
  brand: "text-brand-text",
};

const TONE_BACKGROUND: Record<NotificationTone, string> = {
  danger: "bg-danger/5 hover:bg-danger/10",
  warning: "hover:bg-surface",
  brand: "hover:bg-surface",
};

type NotificationItemProps = {
  notification: NotificationResponse;
  today: string;
  onSelect: () => void;
};

export function NotificationItem({
  notification,
  today,
  onSelect,
}: NotificationItemProps) {
  const tone = getNotificationTone(notification, today);
  const Icon =
    notification.type === "PAYMENT_DUE" ? RepeatIcon : AlertCircleIcon;

  return (
    <li>
      <Link
        href={getNotificationHref(notification)}
        onClick={onSelect}
        className={`flex min-h-11 gap-3 px-4 py-3 ${TONE_BACKGROUND[tone]} ${FOCUS_RING} focus-visible:ring-inset focus-visible:ring-offset-0`}
      >
        <Icon className={`mt-0.5 size-5 shrink-0 ${TONE_TEXT[tone]}`} />
        <span className="min-w-0 flex-1">
          <span className="flex items-start justify-between gap-2">
            <span className={`text-sm font-semibold ${TONE_TEXT[tone]}`}>
              {notification.title}
            </span>
            <time
              dateTime={notification.date}
              className="shrink-0 text-xs text-muted"
            >
              {formatNotificationDate(notification.date, today)}
            </time>
          </span>
          <span className="block text-sm wrap-break-word text-muted">
            {notification.message}
          </span>
        </span>
      </Link>
    </li>
  );
}
