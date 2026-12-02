import { useAuth } from "@/hooks/useAuth";
import { useToast } from "@/hooks/useToast";
import { updateProfile } from "@/lib/api/users";
import { readSessionToken } from "@/lib/auth/session";
import type {
  AuthUserResponse,
  UpdateProfileRequest,
  UserResponse,
} from "@/types/api";

export const PROFILE_UPDATED_MESSAGE = "Profil został zaktualizowany";

type UseUpdateProfileOptions = {
  // Runs after the PUT succeeded and the session user was replaced: closes the dialog.
  onUpdated: () => void;
};

// The session context keeps AuthUserResponse, which has no createdAt.
function toAuthUser(user: UserResponse): AuthUserResponse {
  return {
    id: user.id,
    email: user.email,
    firstName: user.firstName,
    lastName: user.lastName,
    defaultCurrency: user.defaultCurrency,
  };
}

// The returned function rejects when saving fails: the dialog shows the message.
export function useUpdateProfile({
  onUpdated,
}: UseUpdateProfileOptions): (request: UpdateProfileRequest) => Promise<void> {
  const { updateUser } = useAuth();
  const { showToast } = useToast();

  return async function update(request) {
    const token = readSessionToken();
    if (token === undefined) {
      throw new Error("Missing session token");
    }
    const user = await updateProfile(token, request);
    updateUser(toAuthUser(user));
    onUpdated();
    showToast(PROFILE_UPDATED_MESSAGE);
  };
}
