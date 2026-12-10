import { apiRequest } from "@/lib/api/client";
import type {
  AuthResponse,
  ConfirmPasswordResetRequest,
  LoginRequest,
  PasswordResetRequest,
  PasswordResetRequestResponse,
  RegisterRequest,
  UserResponse,
} from "@/types/api";

// No token on purpose: a stale token would make the public endpoint answer 401.
export function registerUser(request: RegisterRequest): Promise<UserResponse> {
  return apiRequest<UserResponse>("/auth/register", {
    method: "POST",
    body: request,
  });
}

// No token here either: /auth/login is public, so a stale token would only cause a 401.
export function loginUser(request: LoginRequest): Promise<AuthResponse> {
  return apiRequest<AuthResponse>("/auth/login", {
    method: "POST",
    body: request,
  });
}

// No token on purpose: the endpoint is public, so a stale token would only cause a 401.
export function requestPasswordReset(
  email: string,
): Promise<PasswordResetRequestResponse> {
  const request: PasswordResetRequest = { email };
  return apiRequest<PasswordResetRequestResponse>(
    "/auth/password-reset/request",
    { method: "POST", body: request },
  );
}

// Answers 204 without a body; a wrong or used token is a 400 with a fieldError on "token".
export function confirmPasswordReset(
  token: string,
  newPassword: string,
): Promise<void> {
  const request: ConfirmPasswordResetRequest = { token, newPassword };
  return apiRequest<void>("/auth/password-reset/confirm", {
    method: "POST",
    body: request,
  });
}

// Unlike register and login, /auth/me is protected: it needs the Bearer token.
export function getCurrentUser(token: string): Promise<UserResponse> {
  return apiRequest<UserResponse>("/auth/me", { token });
}
