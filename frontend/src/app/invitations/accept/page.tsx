"use client";

import { AuthFrame, FormError } from "@/components/auth-frame";
import { useAuth } from "@/components/auth-provider";
import { ApiError } from "@/lib/api";
import { ArrowRight, UsersRound } from "lucide-react";
import { useRouter } from "next/navigation";
import { useEffect, useState } from "react";

export default function AcceptInvitationPage() {
  const { acceptInvitation } = useAuth();
  const router = useRouter();
  const [token] = useState<string | null>(() =>
    typeof window === "undefined" ? null : new URLSearchParams(window.location.hash.slice(1)).get("token"),
  );
  const [fullName, setFullName] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    window.history.replaceState(null, "", window.location.pathname);
  }, []);

  async function submit(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!token) {
      setError("Tautan undangan tidak valid atau sudah kedaluwarsa.");
      return;
    }
    setError(null);
    setSubmitting(true);
    try {
      await acceptInvitation(token, fullName.trim(), password);
      router.replace("/");
    } catch (cause) {
      setError(cause instanceof ApiError ? cause.message : "Undangan belum dapat diterima. Coba lagi.");
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <AuthFrame title="Terima undangan" description="Lengkapi detail akun untuk bergabung ke organisasi Anda.">
      <div className="mb-6 flex items-start gap-3 rounded-xl bg-indigo-50 p-4 text-sm leading-6 text-indigo-900">
        <UsersRound className="mt-0.5 shrink-0 text-indigo-700" size={18} />
        <p>Gunakan nama lengkap dan password baru. Jika email sudah memiliki akun, masukkan password akun tersebut.</p>
      </div>
      {error && <FormError>{error}</FormError>}
      <form className="space-y-5" onSubmit={submit}>
          <label className="block">
            <span className="mb-2 block text-sm font-medium text-slate-700">Nama lengkap</span>
            <input
              autoComplete="name"
              className="h-12 w-full rounded-xl border border-slate-200 px-4 text-sm outline-none focus:border-indigo-400 focus:ring-4 focus:ring-indigo-100"
              onChange={(event) => setFullName(event.target.value)}
              value={fullName}
            />
          </label>
          <label className="block">
            <span className="mb-2 block text-sm font-medium text-slate-700">Password akun</span>
            <input
              autoComplete="new-password"
              className="h-12 w-full rounded-xl border border-slate-200 px-4 text-sm outline-none focus:border-indigo-400 focus:ring-4 focus:ring-indigo-100"
              minLength={12}
              onChange={(event) => setPassword(event.target.value)}
              required
              type="password"
              value={password}
            />
            <span className="mt-1.5 block text-xs text-slate-400">Minimal 12 karakter.</span>
          </label>
          <button
            className="flex h-12 w-full items-center justify-center gap-2 rounded-xl bg-indigo-600 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-60"
            disabled={submitting}
            type="submit"
          >
            {submitting ? "Memproses..." : "Terima undangan"}
            {!submitting && <ArrowRight size={16} />}
          </button>
      </form>
    </AuthFrame>
  );
}
