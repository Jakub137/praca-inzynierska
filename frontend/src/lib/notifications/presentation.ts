import type { NotificationResponse } from "@/types/api";

export type NotificationTone = "danger" | "warning" | "brand";

// Short calendar date without a time zone shift: built and formatted in UTC.
const DAY_MONTH_FORMAT = new Intl.DateTimeFormat("pl-PL", {
  day: "numeric",
  month: "short",
  timeZone: "UTC",
});

const DAY_MONTH_YEAR_FORMAT = new Intl.DateTimeFormat("pl-PL", {
  day: "numeric",
  month: "short",
  year: "numeric",
  timeZone: "UTC",
});

const PLURAL_RULES = new Intl.PluralRules("pl-PL");

const NOTIFICATION_FORMS: Record<Intl.LDMLPluralRule, string> = {
  zero: "powiadomień",
  one: "powiadomienie",
  two: "powiadomienia",
  few: "powiadomienia",
  many: "powiadomień",
  other: "powiadomień",
};

export function getNotificationHref(
  notification: NotificationResponse,
): "/budgets" | "/recurring-payments" {
  return notification.type === "PAYMENT_DUE"
    ? "/recurring-payments"
    : "/budgets";
}

// An overdue payment is as urgent as an exceeded limit.
export function getNotificationTone(
  notification: NotificationResponse,
  today: string,
): NotificationTone {
  switch (notification.type) {
    case "LIMIT_EXCEEDED":
      return "danger";
    case "LIMIT_WARNING":
      return "warning";
    case "PAYMENT_DUE":
      return notification.date < today ? "danger" : "brand";
  }
}

function toUtcDate(isoDate: string): Date {
  return new Date(`${isoDate}T00:00:00Z`);
}

function nextDay(isoDate: string): string {
  const date = toUtcDate(isoDate);
  date.setUTCDate(date.getUTCDate() + 1);
  return date.toISOString().slice(0, 10);
}

export function formatNotificationDate(isoDate: string, today: string): string {
  if (isoDate === today) {
    return "dziś";
  }
  if (isoDate === nextDay(today)) {
    return "jutro";
  }
  const isSameYear = isoDate.slice(0, 4) === today.slice(0, 4);
  const format = isSameYear ? DAY_MONTH_FORMAT : DAY_MONTH_YEAR_FORMAT;
  return format.format(toUtcDate(isoDate));
}

export function formatNotificationsCount(count: number): string {
  return `${count} ${NOTIFICATION_FORMS[PLURAL_RULES.select(count)]}`;
}
