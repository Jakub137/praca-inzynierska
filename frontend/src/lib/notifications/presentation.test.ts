import { describe, expect, it } from "vitest";
import {
  formatNotificationDate,
  formatNotificationsCount,
  getNotificationHref,
  getNotificationTone,
} from "@/lib/notifications/presentation";
import {
  EXCEEDED_NOTIFICATION,
  PAYMENT_NOTIFICATION,
  TEST_TODAY,
} from "@/test-utils/notifications";
import type { NotificationType } from "@/types/api";

describe("notification presentation", () => {
  it.each<[NotificationType, string]>([
    ["LIMIT_EXCEEDED", "/budgets"],
    ["LIMIT_WARNING", "/budgets"],
    ["PAYMENT_DUE", "/recurring-payments"],
  ])("links %s to %s", (type, href) => {
    expect(getNotificationHref({ ...EXCEEDED_NOTIFICATION, type })).toBe(href);
  });

  it.each<[NotificationType, string, string]>([
    ["LIMIT_EXCEEDED", TEST_TODAY, "danger"],
    ["LIMIT_WARNING", TEST_TODAY, "warning"],
    ["PAYMENT_DUE", TEST_TODAY, "brand"],
    ["PAYMENT_DUE", "2026-12-07", "danger"],
  ])("gives %s dated %s the tone %s", (type, date, tone) => {
    const notification = { ...PAYMENT_NOTIFICATION, type, date };

    expect(getNotificationTone(notification, TEST_TODAY)).toBe(tone);
  });

  it.each([
    ["2026-12-08", "dziś"],
    ["2026-12-09", "jutro"],
    ["2026-12-11", "11 gru"],
    ["2025-12-11", "11 gru 2025"],
  ])("writes the date %s as %s", (date, text) => {
    expect(formatNotificationDate(date, TEST_TODAY)).toBe(text);
  });

  it.each([
    [1, "1 powiadomienie"],
    [2, "2 powiadomienia"],
    [5, "5 powiadomień"],
    [22, "22 powiadomienia"],
  ])("counts %i as %s", (count, text) => {
    expect(formatNotificationsCount(count)).toBe(text);
  });
});
