import { useCallback, useEffect, useState } from "react";
import { useAuth } from "@/hooks/useAuth";
import {
  ERROR_STATE,
  type LoadState,
  type SettledState,
} from "@/hooks/useAuthenticatedLoad";
import { getNotifications } from "@/lib/api/notifications";
import { readSessionToken } from "@/lib/auth/session";
import { getTodayIso } from "@/lib/goals/deadline";
import type { NotificationResponse } from "@/types/api";

type NotificationsReady = {
  readonly status: "ready";
  readonly notifications: readonly NotificationResponse[];
  // Calendar day (RRRR-MM-DD, business time zone) read when the list arrived.
  readonly today: string;
};

export type NotificationsState = LoadState<NotificationsReady>;

export type UseNotificationsResult = {
  readonly state: NotificationsState;
  readonly refresh: () => void;
};

async function loadNotifications(): Promise<SettledState<NotificationsReady>> {
  const token = readSessionToken();
  if (token === undefined) {
    return ERROR_STATE;
  }
  try {
    const notifications = await getNotifications(token);
    return { status: "ready", notifications, today: getTodayIso(new Date()) };
  } catch {
    return ERROR_STATE;
  }
}

// Unlike useAuthenticatedLoad, the previous result stays visible while a new request runs,
// so the badge in the header does not blink on every navigation.
// requestKey: a new value (the pathname) starts a new request.
export function useNotifications(requestKey: string): UseNotificationsResult {
  const { status } = useAuth();
  const [attempt, setAttempt] = useState(0);
  const [settled, setSettled] =
    useState<SettledState<NotificationsReady> | null>(null);

  useEffect(() => {
    if (status !== "authenticated") {
      return;
    }
    let isCancelled = false;
    void loadNotifications().then((result) => {
      if (!isCancelled) {
        setSettled(result);
      }
    });
    return () => {
      isCancelled = true;
    };
  }, [status, requestKey, attempt]);

  const refresh = useCallback(() => {
    setAttempt((current) => current + 1);
  }, []);

  if (status !== "authenticated") {
    return { state: { status: "idle" }, refresh };
  }
  return { state: settled ?? { status: "loading" }, refresh };
}
