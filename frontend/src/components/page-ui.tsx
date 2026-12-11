import { AlertCircle, ArrowRight, Inbox, LoaderCircle } from "lucide-react";
import Link from "next/link";
import type { ReactNode } from "react";

export function PageHeading({
  eyebrow,
  title,
  description,
  action,
}: Readonly<{
  eyebrow?: string;
  title: string;
  description?: string;
  action?: ReactNode;
}>) {
  return (
    <div className="mb-7 flex flex-col gap-4 sm:flex-row sm:items-end sm:justify-between">
      <div>
        {eyebrow && <p className="mb-2 text-[10px] font-bold uppercase tracking-[0.16em] text-indigo-600">{eyebrow}</p>}
        <h1 className="text-[26px] font-bold tracking-tight text-slate-950 sm:text-3xl">{title}</h1>
        {description && <p className="mt-2 max-w-2xl text-sm leading-6 text-slate-600">{description}</p>}
      </div>
      {action}
    </div>
  );
}

export function LoadingState({ label = "Memuat data..." }: Readonly<{ label?: string }>) {
  return (
    <div className="flex min-h-48 items-center justify-center gap-2 text-sm text-slate-600">
      <LoaderCircle className="animate-spin text-indigo-600" size={18} />
      {label}
    </div>
  );
}

export function ErrorState({ message, retry }: Readonly<{ message: string; retry: () => void }>) {
  return (
    <div className="rounded-2xl border border-rose-200 bg-rose-50 p-5">
      <div className="flex items-start gap-3">
        <AlertCircle className="mt-0.5 shrink-0 text-rose-600" size={18} />
        <div>
          <p className="text-sm font-semibold text-rose-900">Data belum dapat dimuat</p>
          <p className="mt-1 text-sm leading-6 text-rose-800">{message}</p>
          <button className="mt-3 text-xs font-bold text-rose-900 underline" onClick={retry} type="button">
            Coba lagi
          </button>
        </div>
      </div>
    </div>
  );
}

export function EmptyState({
  title,
  description,
  href,
  actionLabel,
}: Readonly<{ title: string; description: string; href?: string; actionLabel?: string }>) {
  return (
    <div className="flex min-h-56 flex-col items-center justify-center rounded-2xl border border-dashed border-slate-300 bg-white px-5 text-center">
      <div className="grid size-11 place-items-center rounded-xl bg-slate-100 text-slate-500">
        <Inbox size={20} />
      </div>
      <h3 className="mt-4 text-sm font-semibold text-slate-900">{title}</h3>
      <p className="mt-1 max-w-md text-xs leading-5 text-slate-600">{description}</p>
      {href && actionLabel && (
        <Link className="mt-4 inline-flex items-center gap-1 text-xs font-bold text-indigo-600" href={href}>
          {actionLabel}
          <ArrowRight size={13} />
        </Link>
      )}
    </div>
  );
}

const statusStyles: Record<string, string> = {
  ACTIVE: "bg-emerald-50 text-emerald-700 ring-emerald-600/15",
  GOOD: "bg-emerald-50 text-emerald-700 ring-emerald-600/15",
  EXCELLENT: "bg-emerald-50 text-emerald-700 ring-emerald-600/15",
  SUBMITTED: "bg-blue-50 text-blue-700 ring-blue-600/15",
  OPEN: "bg-blue-50 text-blue-700 ring-blue-600/15",
  UNDER_REVIEW: "bg-amber-50 text-amber-700 ring-amber-600/15",
  ASSIGNED: "bg-violet-50 text-violet-700 ring-violet-600/15",
  APPROVED: "bg-emerald-50 text-emerald-700 ring-emerald-600/15",
  IN_PROGRESS: "bg-indigo-50 text-indigo-700 ring-indigo-600/15",
  PENDING_VERIFICATION: "bg-amber-50 text-amber-700 ring-amber-600/15",
  FAIR: "bg-amber-50 text-amber-700 ring-amber-600/15",
  POOR: "bg-orange-50 text-orange-700 ring-orange-600/15",
  CRITICAL: "bg-rose-50 text-rose-700 ring-rose-600/15",
  REJECTED: "bg-rose-50 text-rose-700 ring-rose-600/15",
  CANCELLED: "bg-slate-100 text-slate-600 ring-slate-500/15",
  CLOSED: "bg-slate-100 text-slate-600 ring-slate-500/15",
  COMPLETED: "bg-emerald-50 text-emerald-700 ring-emerald-600/15",
  RESOLVED: "bg-emerald-50 text-emerald-700 ring-emerald-600/15",
  UNDER_MAINTENANCE: "bg-amber-50 text-amber-700 ring-amber-600/15",
  INACTIVE: "bg-slate-100 text-slate-600 ring-slate-500/15",
  RETIRED: "bg-slate-100 text-slate-600 ring-slate-500/15",
};

const statusLabels: Record<string, string> = {
  ACTIVE: "Aktif",
  UNDER_MAINTENANCE: "Dalam maintenance",
  INACTIVE: "Nonaktif",
  RETIRED: "Dipensiunkan",
  EXCELLENT: "Sangat baik",
  GOOD: "Baik",
  FAIR: "Cukup",
  POOR: "Kurang",
  CRITICAL: "Kritis",
  SUBMITTED: "Diajukan",
  UNDER_REVIEW: "Ditinjau",
  APPROVED: "Disetujui",
  REJECTED: "Ditolak",
  IN_PROGRESS: "Dikerjakan",
  RESOLVED: "Selesai",
  CLOSED: "Ditutup",
  OPEN: "Terbuka",
  ASSIGNED: "Ditugaskan",
  PENDING_VERIFICATION: "Menunggu verifikasi",
  COMPLETED: "Tuntas",
  CANCELLED: "Dibatalkan",
};

export function StatusBadge({ value }: Readonly<{ value: string }>) {
  return (
    <span className={`inline-flex items-center rounded-full px-2.5 py-1 text-[10px] font-bold ring-1 ring-inset ${statusStyles[value] ?? "bg-slate-100 text-slate-600 ring-slate-500/15"}`}>
      {statusLabels[value] ?? value.replaceAll("_", " ")}
    </span>
  );
}

export function formatDate(value: string | null | undefined) {
  if (!value) return "—";
  return new Intl.DateTimeFormat("id-ID", { dateStyle: "medium" }).format(new Date(value));
}

export function formatNumber(value: number) {
  return new Intl.NumberFormat("id-ID").format(value);
}
