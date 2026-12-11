import { Boxes, ShieldCheck } from "lucide-react";
import Link from "next/link";
import type { ReactNode } from "react";

export function AuthFrame({
  title,
  description,
  children,
}: Readonly<{ title: string; description: string; children: ReactNode }>) {
  return (
    <main className="grid min-h-screen bg-white lg:grid-cols-[minmax(0,1.05fr)_minmax(460px,0.95fr)]">
      <section className="relative hidden overflow-hidden bg-[#10152a] px-12 py-10 text-white lg:flex lg:flex-col lg:justify-between xl:px-20">
        <div className="absolute -right-36 -top-32 size-[520px] rounded-full border border-white/10" />
        <div className="absolute -right-16 -top-12 size-[330px] rounded-full border border-white/10" />
        <div className="absolute -bottom-48 -left-20 size-[440px] rounded-full bg-indigo-500/15 blur-3xl" />
        <Link className="relative flex items-center gap-3" href="/">
          <div className="grid size-10 place-items-center rounded-xl bg-indigo-500">
            <Boxes size={21} />
          </div>
          <span className="text-lg font-bold tracking-tight">OpsCore</span>
        </Link>
        <div className="relative max-w-xl pb-8">
          <div className="mb-6 inline-flex items-center gap-2 rounded-full border border-white/15 bg-white/5 px-3 py-1.5 text-xs font-medium text-indigo-100">
            <ShieldCheck size={14} />
            Operations, aligned
          </div>
          <h1 className="text-4xl font-semibold leading-tight tracking-tight xl:text-5xl">
            Satu ruang kerja untuk operasi yang lebih terarah.
          </h1>
          <p className="mt-5 max-w-lg text-sm leading-7 text-slate-300">
            Kelola aset, permintaan maintenance, dan pekerjaan tim dengan visibilitas dan akuntabilitas yang lebih baik.
          </p>
        </div>
        <p className="relative text-xs text-slate-400">Enterprise Operations Management Platform</p>
      </section>

      <section className="flex items-center justify-center px-5 py-12 sm:px-10">
        <div className="w-full max-w-[410px]">
          <Link className="mb-10 flex items-center gap-2.5 lg:hidden" href="/">
            <span className="grid size-9 place-items-center rounded-xl bg-indigo-600 text-white">
              <Boxes size={18} />
            </span>
            <span className="font-bold tracking-tight text-slate-900">OpsCore</span>
          </Link>
          <p className="text-xs font-bold uppercase tracking-[0.16em] text-indigo-600">Selamat datang</p>
          <h2 className="mt-2 text-3xl font-semibold tracking-tight text-slate-950">{title}</h2>
          <p className="mt-2 text-sm leading-6 text-slate-500">{description}</p>
          <div className="mt-8">{children}</div>
          <p className="mt-10 text-center text-[11px] leading-5 text-slate-600">
            Dengan melanjutkan, Anda menyetujui kebijakan penggunaan organisasi Anda.
          </p>
        </div>
      </section>
    </main>
  );
}

export function FormError({ children }: Readonly<{ children: ReactNode }>) {
  return (
    <p className="rounded-xl border border-rose-200 bg-rose-50 px-3.5 py-3 text-sm leading-5 text-rose-700" role="alert">
      {children}
    </p>
  );
}
