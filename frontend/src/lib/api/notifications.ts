import { apiRequest } from "@/lib/api/client";
import type { NotificationResponse } from "@/types/api";

// /notifications is protected: it needs the Bearer token.
export function getNotifications(
  token: string,
): Promise<readonly NotificationResponse[]> {
  return apiRequest<readonly NotificationResponse[]>("/notifications", {
    token,
  });
}
