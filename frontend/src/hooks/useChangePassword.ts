import { useToast } from "@/hooks/useToast";
import { changePassword } from "@/lib/api/users";
import { readSessionToken } from "@/lib/auth/session";
import { PASSWORD_CHANGED_MESSAGE } from "@/lib/password/passwordForm";
import type { ChangePasswordRequest } from "@/types/api";

// The returned function rejects when saving fails: the dialog shows the message.
// The session user does not change, so the session context is not touched.
export function useChangePassword(): (
  request: ChangePasswordRequest,
) => Promise<void> {
  const { showToast } = useToast();

  return async function change(request) {
    const token = readSessionToken();
    if (token === undefined) {
      throw new Error("Missing session token");
    }
    await changePassword(token, request);
    showToast(PASSWORD_CHANGED_MESSAGE);
  };
}
