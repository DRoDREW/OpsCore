"use client";

import { AuthFrame, FormError } from "@/components/auth-frame";
import { apiRequest, ApiError } from "@/lib/api";
import { zodResolver } from "@hookform/resolvers/zod";
import { ArrowRight, CheckCircle2 } from "lucide-react";
import Link from "next/link";
import { useEffect, useState } from "react";
import { useForm } from "react-hook-form";
import { z } from "zod";

const schema = z
  .object({
    password: z.string().min(12, "Password minimal 12 karakter.").max(72, "Password maksimal 72 karakter."),
    confirmPassword: z.string(),
  })
  .refine((value) => value.password === value.confirmPassword, {
    path: ["confirmPassword"],
    message: "Konfirmasi password tidak sama.",
  });
type FormValues = z.infer<typeof schema>;

export default function ResetPasswordPage() {
  const [token] = useState<string | null>(() =>
    typeof window === "undefined" ? null : new URLSearchParams(window.location.hash.slice(1)).get("token"),
  );
  const [success, setSuccess] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const form = useForm<FormValues>({ resolver: zodResolver(schema), defaultValues: { password: "", confirmPassword: "" } });

  useEffect(() => {
    window.history.replaceState(null, "", window.location.pathname);
  }, []);

  async function submit(values: FormValues) {
    if (!token) {
      setError("Tautan reset tidak valid atau sudah kedaluwarsa.");
      return;
    }
    setError(null);
    try {
      await apiRequest(
        "/auth/password/reset",
        { method: "POST", body: JSON.stringify({ token, password: values.password }) },
        { retryUnauthorized: false },
      );
      setSuccess(true);
    } catch (cause) {
      setError(cause instanceof ApiError ? cause.message : "Password belum dapat diperbarui. Coba lagi.");
    }
  }

  return (
    <AuthFrame title={success ? "Password diperbarui" : "Buat password baru"} description="Pilih password kuat yang belum pernah digunakan.">
      {success ? (
        <div className="rounded-2xl border border-emerald-200 bg-emerald-50 p-5">
          <CheckCircle2 className="text-emerald-700" size={25} />
          <p className="mt-3 text-sm leading-6 text-emerald-900">Password berhasil diganti. Sesi lama telah dicabut.</p>
          <Link className="mt-4 inline-block text-sm font-semibold text-emerald-800 underline" href="/login">Masuk kembali</Link>
        </div>
      ) : (
        <form className="space-y-5" noValidate onSubmit={form.handleSubmit(submit)}>
          {error && <FormError>{error}</FormError>}
          <label className="block">
            <span className="mb-2 block text-sm font-medium text-slate-700">Password baru</span>
            <input
              autoComplete="new-password"
              className="h-12 w-full rounded-xl border border-slate-200 px-4 text-sm outline-none focus:border-indigo-400 focus:ring-4 focus:ring-indigo-100"
              type="password"
              {...form.register("password")}
            />
            {form.formState.errors.password && (
              <span className="mt-1.5 block text-xs text-rose-600">{form.formState.errors.password.message}</span>
            )}
          </label>
          <label className="block">
            <span className="mb-2 block text-sm font-medium text-slate-700">Ulangi password</span>
            <input
              autoComplete="new-password"
              className="h-12 w-full rounded-xl border border-slate-200 px-4 text-sm outline-none focus:border-indigo-400 focus:ring-4 focus:ring-indigo-100"
              type="password"
              {...form.register("confirmPassword")}
            />
            {form.formState.errors.confirmPassword && (
              <span className="mt-1.5 block text-xs text-rose-600">{form.formState.errors.confirmPassword.message}</span>
            )}
          </label>
          <button
            className="flex h-12 w-full items-center justify-center gap-2 rounded-xl bg-indigo-600 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-60"
            disabled={form.formState.isSubmitting}
            type="submit"
          >
            {form.formState.isSubmitting ? "Menyimpan..." : "Simpan password baru"}
            {!form.formState.isSubmitting && <ArrowRight size={16} />}
          </button>
        </form>
      )}
    </AuthFrame>
  );
}
