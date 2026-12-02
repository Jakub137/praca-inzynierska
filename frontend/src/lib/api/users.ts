import { apiRequest } from "@/lib/api/client";
import type {
  ChangePasswordRequest,
  UpdateProfileRequest,
  UserResponse,
} from "@/types/api";

// Protected endpoint: it needs the Bearer token (unlike register and login).
export function updateProfile(
  token: string,
  request: UpdateProfileRequest,
): Promise<UserResponse> {
  return apiRequest<UserResponse>("/users/profile", {
    method: "PUT",
    body: request,
    token,
  });
}

// 204 without a body: the session and the token stay valid.
export function changePassword(
  token: string,
  request: ChangePasswordRequest,
): Promise<void> {
  return apiRequest<void>("/users/password", {
    method: "PUT",
    body: request,
    token,
  });
}
