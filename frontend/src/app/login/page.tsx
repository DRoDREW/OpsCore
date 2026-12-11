"use client";

import { AuthFrame, FormError } from "@/components/auth-frame";
import { useAuth } from "@/components/auth-provider";
import { ApiError } from "@/lib/api";
import { zodResolver } from "@hookform/resolvers/zod";
import { ArrowRight, Eye, EyeOff, LockKeyhole, Mail } from "lucide-react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useState } from "react";
import { useForm } from "react-hook-form";
import { z } from "zod";

const loginSchema = z.object({
  email: z.email("Masukkan alamat email yang valid."),
  password: z.string().min(1, "Password wajib diisi."),
});
type LoginValues = z.infer<typeof loginSchema>;

export default function LoginPage() {
  const { signIn, status } = useAuth();
  const router = useRouter();
  const [formError, setFormError] = useState<string | null>(null);
  const [showPassword, setShowPassword] = useState(false);
  const form = useForm<LoginValues>({
    resolver: zodResolver(loginSchema),
    defaultValues: { email: "", password: "" },
  });

  async function submit(values: LoginValues) {
    setFormError(null);
    try {
      await signIn(values.email.trim(), values.password);
      router.replace("/");
    } catch (error) {
      setFormError(error instanceof ApiError ? error.message : "Login gagal. Periksa koneksi lalu coba lagi.");
    }
  }

  return (
    <AuthFrame title="Masuk ke akun" description="Gunakan akun organisasi Anda untuk melanjutkan.">
      <form className="space-y-5" noValidate onSubmit={form.handleSubmit(submit)}>
        {formError && <FormError>{formError}</FormError>}
        <label className="block">
          <span className="mb-2 block text-sm font-medium text-slate-700">Email</span>
          <span className="relative block">
            <Mail className="absolute left-3.5 top-1/2 -translate-y-1/2 text-slate-400" size={17} />
            <input
              autoComplete="email"
              className="h-12 w-full rounded-xl border border-slate-200 bg-white pl-11 pr-4 text-sm outline-none transition placeholder:text-slate-400 focus:border-indigo-400 focus:ring-4 focus:ring-indigo-100"
              placeholder="nama@perusahaan.com"
              type="email"
              {...form.register("email")}
            />
          </span>
          {form.formState.errors.email && (
            <span className="mt-1.5 block text-xs text-rose-600">{form.formState.errors.email.message}</span>
          )}
        </label>

        <label className="block">
          <span className="mb-2 block text-sm font-medium text-slate-700">Password</span>
          <span className="relative block">
            <LockKeyhole className="absolute left-3.5 top-1/2 -translate-y-1/2 text-slate-400" size={17} />
            <input
              autoComplete="current-password"
              className="h-12 w-full rounded-xl border border-slate-200 bg-white pl-11 pr-12 text-sm outline-none transition placeholder:text-slate-400 focus:border-indigo-400 focus:ring-4 focus:ring-indigo-100"
              placeholder="Masukkan password"
              type={showPassword ? "text" : "password"}
              {...form.register("password")}
            />
            <button
              aria-label={showPassword ? "Sembunyikan password" : "Tampilkan password"}
              className="absolute right-3 top-1/2 -translate-y-1/2 rounded-md p-1 text-slate-400 hover:text-slate-700"
              onClick={() => setShowPassword((visible) => !visible)}
              type="button"
            >
              {showPassword ? <EyeOff size={17} /> : <Eye size={17} />}
            </button>
          </span>
          {form.formState.errors.password && (
            <span className="mt-1.5 block text-xs text-rose-600">{form.formState.errors.password.message}</span>
          )}
        </label>

        <div className="-mt-2 flex justify-end">
          <Link className="text-xs font-semibold text-indigo-600 hover:text-indigo-700" href="/forgot-password">
            Lupa password?
          </Link>
        </div>

        <button
          className="flex h-12 w-full items-center justify-center gap-2 rounded-xl bg-indigo-600 text-sm font-semibold text-white shadow-sm shadow-indigo-200 transition hover:bg-indigo-700 disabled:cursor-not-allowed disabled:bg-indigo-700"
          disabled={form.formState.isSubmitting || status === "checking"}
          type="submit"
        >
          {form.formState.isSubmitting ? "Memverifikasi..." : "Masuk"}
          {!form.formState.isSubmitting && <ArrowRight size={16} />}
        </button>
      </form>
      <div className="mt-7 flex items-center gap-3 text-xs text-slate-600">
        <span className="h-px flex-1 bg-slate-200" />
        akses dikelola administrator
        <span className="h-px flex-1 bg-slate-200" />
      </div>
    </AuthFrame>
  );
}
