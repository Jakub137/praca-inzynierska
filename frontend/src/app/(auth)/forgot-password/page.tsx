import type { Metadata } from "next";
import { AuthBrandHeader } from "@/components/auth/AuthBrandHeader";
import { ForgotPasswordForm } from "@/components/auth/ForgotPasswordForm";

export const metadata: Metadata = { title: "Nie pamiętasz hasła" };

export default function ForgotPasswordPage() {
  return (
    <div className="w-full max-w-md">
      <AuthBrandHeader />
      <ForgotPasswordForm />
    </div>
  );
}
