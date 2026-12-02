import { apiRequest } from "@/lib/api/client";
import type { UpdateProfileRequest, UserResponse } from "@/types/api";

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
