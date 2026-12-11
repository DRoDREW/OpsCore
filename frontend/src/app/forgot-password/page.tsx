"use client";

import { AuthFrame, FormError } from "@/components/auth-frame";
import { apiRequest, ApiError } from "@/lib/api";
import { zodResolver } from "@hookform/resolvers/zod";
import { ArrowLeft, ArrowRight, MailCheck } from "lucide-react";
import Link from "next/link";
import { useState } from "react";
import { useForm } from "react-hook-form";
import { z } from "zod";

const schema = z.object({ email: z.email("Masukkan alamat email yang valid.") });
type FormValues = z.infer<typeof schema>;

export default function ForgotPasswordPage() {
  const [message, setMessage] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const form = useForm<FormValues>({ resolver: zodResolver(schema), defaultValues: { email: "" } });

  async function submit(values: FormValues) {
    setError(null);
    setMessage(null);
    try {
      const result = await apiRequest<{ message: string }>(
        "/auth/password/forgot",
        { method: "POST", body: JSON.stringify({ email: values.email.trim() }) },
        { retryUnauthorized: false },
      );
      setMessage(result.message);
    } catch (cause) {
      setError(cause instanceof ApiError ? cause.message : "Permintaan gagal. Coba lagi nanti.");
    }
  }

  return (
    <AuthFrame title="Reset password" description="Kami akan mengirim tautan pemulihan jika akun dapat ditemukan.">
      {message ? (
        <div className="rounded-2xl border border-emerald-200 bg-emerald-50 p-5">
          <MailCheck className="text-emerald-700" size={24} />
          <p className="mt-3 text-sm font-semibold text-emerald-900">Periksa inbox Anda</p>
          <p className="mt-1 text-sm leading-6 text-emerald-800">{message}</p>
        </div>
      ) : (
        <form className="space-y-5" noValidate onSubmit={form.handleSubmit(submit)}>
          {error && <FormError>{error}</FormError>}
          <label className="block">
            <span className="mb-2 block text-sm font-medium text-slate-700">Email akun</span>
            <input
              autoComplete="email"
              className="h-12 w-full rounded-xl border border-slate-200 px-4 text-sm outline-none focus:border-indigo-400 focus:ring-4 focus:ring-indigo-100"
              placeholder="nama@perusahaan.com"
              type="email"
              {...form.register("email")}
            />
            {form.formState.errors.email && (
              <span className="mt-1.5 block text-xs text-rose-600">{form.formState.errors.email.message}</span>
            )}
          </label>
          <button
            className="flex h-12 w-full items-center justify-center gap-2 rounded-xl bg-indigo-600 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-60"
            disabled={form.formState.isSubmitting}
            type="submit"
          >
            {form.formState.isSubmitting ? "Mengirim..." : "Kirim tautan reset"}
            {!form.formState.isSubmitting && <ArrowRight size={16} />}
          </button>
        </form>
      )}
      <Link className="mt-7 inline-flex items-center gap-2 text-sm font-semibold text-slate-500 hover:text-indigo-700" href="/login">
        <ArrowLeft size={15} />
        Kembali ke login
      </Link>
    </AuthFrame>
  );
}
