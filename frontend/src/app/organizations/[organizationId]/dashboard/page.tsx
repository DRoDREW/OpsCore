"use client";

import { PageHeading, StatusBadge, ErrorState, LoadingState, formatDate, formatNumber } from "@/components/page-ui";
import { apiRequest } from "@/lib/api";
import type { Asset, MaintenanceRequest, PageResponse, WorkOrder } from "@/lib/types";
import { useQuery } from "@tanstack/react-query";
import { ArrowRight, ArrowUpRight, Boxes, ClipboardCheck, Clock3, FileBarChart, Wrench } from "lucide-react";
import Link from "next/link";
import { useParams } from "next/navigation";

type Overview = {
  assets: PageResponse<Asset>;
  requests: PageResponse<MaintenanceRequest>;
  workOrders: PageResponse<WorkOrder>;
};

export default function DashboardPage() {
  const { organizationId } = useParams<{ organizationId: string }>();
  const overview = useQuery({
    queryKey: ["overview", organizationId],
    queryFn: async () => {
      const base = `/organizations/${organizationId}`;
      const [assets, requests, workOrders] = await Promise.all([
        apiRequest<PageResponse<Asset>>(`${base}/assets?page=0&size=100&sort=updatedAt&direction=DESC`),
        apiRequest<PageResponse<MaintenanceRequest>>(`${base}/maintenance-requests?page=0&size=100`),
        apiRequest<PageResponse<WorkOrder>>(`${base}/work-orders?page=0&size=100`),
      ]);
      return { assets, requests, workOrders } satisfies Overview;
    },
  });

  if (overview.isLoading) return <LoadingState label="Menyiapkan ringkasan operasi..." />;
  if (overview.isError) {
    return <ErrorState message={overview.error.message} retry={() => void overview.refetch()} />;
  }
  const data = overview.data;
  if (!data) return null;

  const activeAssets = data.assets.items.filter((asset) => asset.status === "ACTIVE").length;
  const openRequests = data.requests.items.filter((request) =>
    ["SUBMITTED", "UNDER_REVIEW", "APPROVED"].includes(request.status),
  ).length;
  const activeOrders = data.workOrders.items.filter((order) =>
    ["OPEN", "ASSIGNED", "IN_PROGRESS", "PENDING_VERIFICATION"].includes(order.status),
  ).length;
  const pendingVerification = data.workOrders.items.filter((order) => order.status === "PENDING_VERIFICATION").length;

  const metrics = [
    { label: "Total aset", value: data.assets.totalItems, detail: `${formatNumber(activeAssets)} aktif pada data terbaru`, icon: Boxes, tone: "indigo" },
    { label: "Permintaan terbuka", value: openRequests, detail: `${formatNumber(data.requests.totalItems)} total · terbuka dari 100 terbaru`, icon: Wrench, tone: "amber" },
    { label: "Work order aktif", value: activeOrders, detail: `${formatNumber(data.workOrders.totalItems)} total · aktif dari 100 terbaru`, icon: ClipboardCheck, tone: "violet" },
    { label: "Menunggu verifikasi", value: pendingVerification, detail: "Pada 100 pekerjaan terbaru", icon: Clock3, tone: "emerald" },
  ] as const;

  return (
    <>
      <PageHeading
        eyebrow="Dashboard"
        title="Ringkasan operasi"
        description="Pantau aset, permintaan maintenance, dan pekerjaan tim dari data organisasi Anda."
        action={
          <Link className="inline-flex h-10 items-center gap-2 rounded-xl bg-indigo-600 px-4 text-xs font-semibold text-white shadow-sm shadow-indigo-200 hover:bg-indigo-700" href={`/organizations/${organizationId}/maintenance-requests`}>
            Buat permintaan
            <ArrowRight size={15} />
          </Link>
        }
      />

      <section className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
        {metrics.map(({ label, value, detail, icon: Icon, tone }) => (
          <article className="rounded-2xl border border-slate-200/80 bg-white p-5 shadow-[0_1px_2px_rgba(15,23,42,0.03)]" key={label}>
            <div className="flex items-start justify-between">
              <span className="text-xs font-semibold text-slate-600">{label}</span>
              <span className={`grid size-9 place-items-center rounded-xl ${tone === "indigo" ? "bg-indigo-50 text-indigo-600" : tone === "amber" ? "bg-amber-50 text-amber-600" : tone === "violet" ? "bg-violet-50 text-violet-600" : "bg-emerald-50 text-emerald-600"}`}>
                <Icon size={17} />
              </span>
            </div>
            <div className="mt-4 text-3xl font-bold tracking-tight text-slate-950">{formatNumber(value)}</div>
            <p className="mt-1 text-[11px] text-slate-600">{detail}</p>
          </article>
        ))}
      </section>

      <section className="mt-6 grid gap-5 xl:grid-cols-[1.4fr_0.9fr]">
        <article className="rounded-2xl border border-slate-200/80 bg-white p-5 sm:p-6">
          <div className="flex items-center justify-between gap-4">
            <div>
              <h2 className="text-sm font-bold text-slate-900">Permintaan terbaru</h2>
              <p className="mt-1 text-xs text-slate-600">Data sesuai akses akun Anda</p>
            </div>
            <Link className="text-xs font-bold text-indigo-600 hover:text-indigo-700" href={`/organizations/${organizationId}/maintenance-requests`}>
              Lihat semua
            </Link>
          </div>
          {data.requests.items.length === 0 ? (
            <div className="mt-5 rounded-xl bg-slate-50 p-8 text-center text-xs text-slate-600">Belum ada permintaan maintenance.</div>
          ) : (
            <div className="mt-5 overflow-x-auto">
              <table className="w-full min-w-[560px] text-left">
                <thead>
                  <tr className="border-b border-slate-100 text-[10px] font-bold uppercase tracking-wider text-slate-600">
                    <th className="pb-3 pr-4">Permintaan</th>
                    <th className="pb-3 pr-4">Prioritas</th>
                    <th className="pb-3 pr-4">Status</th>
                    <th className="pb-3 text-right">Diajukan</th>
                  </tr>
                </thead>
                <tbody>
                  {data.requests.items.slice(0, 6).map((request) => (
                    <tr className="border-b border-slate-50 last:border-0" key={request.id}>
                      <td className="py-3.5 pr-4">
                        <p className="max-w-56 truncate text-xs font-semibold text-slate-800">{request.title}</p>
                        <p className="mt-1 text-[10px] text-slate-600">{request.category}</p>
                      </td>
                      <td className="py-3.5 pr-4 text-xs font-medium text-slate-600">{request.priority}</td>
                      <td className="py-3.5 pr-4"><StatusBadge value={request.status} /></td>
                      <td className="py-3.5 text-right text-[11px] text-slate-600">{formatDate(request.submittedAt)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </article>

        <article className="rounded-2xl border border-slate-200/80 bg-white p-5 sm:p-6">
          <div>
            <h2 className="text-sm font-bold text-slate-900">Status work order</h2>
            <p className="mt-1 text-xs text-slate-600">Distribusi dari pekerjaan terbaru yang dimuat</p>
          </div>
          <div className="mt-5 space-y-4">
            {(["OPEN", "ASSIGNED", "IN_PROGRESS", "PENDING_VERIFICATION", "COMPLETED", "CANCELLED"] as const).map((status) => {
              const count = data.workOrders.items.filter((order) => order.status === status).length;
              const percentage = data.workOrders.items.length ? (count / data.workOrders.items.length) * 100 : 0;
              return (
                <div key={status}>
                  <div className="mb-1.5 flex items-center justify-between">
                    <StatusBadge value={status} />
                    <span className="text-xs font-semibold tabular-nums text-slate-600">{count}</span>
                  </div>
                  <div className="h-1.5 overflow-hidden rounded-full bg-slate-100">
                    <div className="h-full rounded-full bg-indigo-500 transition-all" style={{ width: `${percentage}%` }} />
                  </div>
                </div>
              );
            })}
          </div>
          <p className="mt-5 border-t border-slate-100 pt-4 text-[10px] leading-5 text-slate-600">
            Ringkasan status di atas menggunakan hingga 100 item terbaru yang dikembalikan API; total aset/permintaan/pekerjaan memakai total hasil API.
          </p>
        </article>
      </section>

      <section className="mt-6 grid gap-4 md:grid-cols-3">
        {[
          { title: "Daftar aset", description: "Cari dan kelola inventaris organisasi.", href: "assets", icon: Boxes, tone: "bg-indigo-50 text-indigo-600" },
          { title: "Work order", description: "Lacak progres pekerjaan dan penugasan.", href: "work-orders", icon: ClipboardCheck, tone: "bg-violet-50 text-violet-600" },
          { title: "Laporan", description: "Tinjau dan ekspor data yang tersedia.", href: "reports", icon: FileBarChart, tone: "bg-emerald-50 text-emerald-600" },
        ].map(({ title, description, href, icon: Icon, tone }) => (
          <Link className="group flex items-center gap-4 rounded-2xl border border-slate-200/80 bg-white p-4 transition hover:-translate-y-0.5 hover:border-indigo-200 hover:shadow-sm" href={`/organizations/${organizationId}/${href}`} key={title}>
            <span className={`grid size-11 place-items-center rounded-xl ${tone}`}><Icon size={20} /></span>
            <span className="min-w-0 flex-1">
              <span className="block text-xs font-bold text-slate-800">{title}</span>
              <span className="mt-1 block text-[11px] text-slate-600">{description}</span>
            </span>
            <span className="flex items-center gap-1 text-[10px] font-semibold text-slate-600 group-hover:text-indigo-600">
              Buka <ArrowUpRight size={13} />
            </span>
          </Link>
        ))}
      </section>
    </>
  );
}
