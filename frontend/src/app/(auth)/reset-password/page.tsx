import type { Metadata } from "next";
import { AuthBrandHeader } from "@/components/auth/AuthBrandHeader";
import { ResetPasswordForm } from "@/components/auth/ResetPasswordForm";
import { readResetToken } from "@/lib/password/resetPasswordForm";

export const metadata: Metadata = { title: "Ustaw nowe hasło" };

type ResetPasswordPageProps = {
  searchParams: Promise<{ [key: string]: string | string[] | undefined }>;
};

export default async function ResetPasswordPage({
  searchParams,
}: ResetPasswordPageProps) {
  const { token } = await searchParams;

  return (
    <div className="w-full max-w-md">
      <AuthBrandHeader />
      <ResetPasswordForm token={readResetToken(token)} />
    </div>
  );
}
