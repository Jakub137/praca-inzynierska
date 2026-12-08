import type { NotificationResponse } from "@/types/api";

export const TEST_TODAY = "2026-12-08";

export const EXCEEDED_NOTIFICATION: NotificationResponse = {
  type: "LIMIT_EXCEEDED",
  title: "Przekroczony limit",
  message: "Limit w kategorii Rozrywka przekroczony o 84,20\u00A0zł",
  relatedId: 2,
  date: TEST_TODAY,
};

export const PAYMENT_NOTIFICATION: NotificationResponse = {
  type: "PAYMENT_DUE",
  title: "Nadchodząca płatność",
  message: "Netflix – płatność za 3 dni: 43,00\u00A0zł",
  relatedId: 7,
  date: "2026-12-11",
};
