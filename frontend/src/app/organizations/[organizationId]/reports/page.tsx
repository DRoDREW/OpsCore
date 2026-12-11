"use client";

import { ErrorState, LoadingState, PageHeading, StatusBadge, formatDate, formatNumber } from "@/components/page-ui";
import { apiRequest } from "@/lib/api";
import { serializeCsv } from "@/lib/report-csv.mjs";
import type { Asset, MaintenanceRequest, PageResponse, WorkOrder } from "@/lib/types";
import { useQuery } from "@tanstack/react-query";
import { Download, FileBarChart, FileText } from "lucide-react";
import { useParams } from "next/navigation";
import { useState } from "react";

type ReportType = "assets" | "maintenance-requests" | "work-orders";
const reportOptions: Array<{ id: ReportType; label: string; description: string }> = [
  { id: "assets", label: "Inventaris aset", description: "Daftar aset aktif yang tersedia bagi akun Anda." },
  { id: "maintenance-requests", label: "Permintaan maintenance", description: "Permintaan dan status pemeliharaan yang dapat Anda lihat." },
  { id: "work-orders", label: "Work orders", description: "Status pekerjaan dan daftar teknisi yang ditugaskan." },
];

export default function ReportsPage() {
  const { organizationId } = useParams<{ organizationId: string }>();
  const [report, setReport] = useState<ReportType>("assets");
  const [downloadMessage, setDownloadMessage] = useState<string | null>(null);
  const data = useQuery({
    queryKey: ["report", organizationId, report],
    queryFn: async () => {
      const path = report === "assets"
        ? `/organizations/${organizationId}/assets?page=0&size=100&sort=updatedAt&direction=DESC`
        : `/organizations/${organizationId}/${report}?page=0&size=100`;
      if (report === "assets") return apiRequest<PageResponse<Asset>>(path);
      if (report === "maintenance-requests") return apiRequest<PageResponse<MaintenanceRequest>>(path);
      return apiRequest<PageResponse<WorkOrder>>(path);
    },
  });

  function exportCsv() {
    const rows = data.data?.items;
    if (!rows?.length) {
      setDownloadMessage("Tidak ada baris pada halaman ini untuk diekspor.");
      return;
    }
    const records = rows.map((row) => {
      if (report === "assets") {
        const asset = row as Asset;
        return [asset.assetTag, asset.name, asset.category, asset.location, asset.status, asset.condition, asset.purchaseDate, asset.warrantyExpiration];
      }
      if (report === "maintenance-requests") {
        const request = row as MaintenanceRequest;
        return [request.title, request.category, request.priority, request.status, request.submittedAt, request.reporterId];
      }
      const order = row as WorkOrder;
      return [order.id, order.maintenanceRequestId, order.description, order.priority, order.status, order.dueAt, order.assignments.map((person) => person.fullName).join("; ")];
    });
    const columns = report === "assets"
      ? ["Tag aset", "Nama", "Kategori", "Lokasi", "Status", "Kondisi", "Tanggal pembelian", "Garansi"]
      : report === "maintenance-requests"
        ? ["Judul", "Kategori", "Prioritas", "Status", "Diajukan", "Reporter ID"]
        : ["Work order ID", "Request ID", "Deskripsi", "Prioritas", "Status", "Tenggat", "Teknisi"];
    const csv = serializeCsv(columns, records);
    const blob = new Blob(["\uFEFF", csv], { type: "text/csv;charset=utf-8" });
    const url = URL.createObjectURL(blob);
    const link = document.createElement("a");
    link.href = url;
    link.download = `opscore-${report}-${new Date().toISOString().slice(0, 10)}.csv`;
    link.click();
    URL.revokeObjectURL(url);
    setDownloadMessage(`${rows.length} baris halaman ini diekspor. API belum menyediakan ekspor seluruh dataset.`);
  }

  return (
    <>
      <PageHeading eyebrow="Analitik" title="Laporan operasional" description="Tinjau data aktual tenant dan ekspor hasil yang tersedia." />
      <div className="grid gap-4 lg:grid-cols-[270px_minmax(0,1fr)]">
        <aside className="space-y-2">
          {reportOptions.map((option) => <button className={`w-full rounded-2xl border p-4 text-left transition ${report === option.id ? "border-indigo-200 bg-indigo-50/60 shadow-sm" : "border-slate-200/80 bg-white hover:border-slate-300"}`} key={option.id} onClick={() => { setReport(option.id); setDownloadMessage(null); }} type="button"><span className="flex items-center justify-between"><span className="text-xs font-bold text-slate-800">{option.label}</span><FileText className={report === option.id ? "text-indigo-600" : "text-slate-300"} size={16} /></span><span className="mt-2 block text-[10px] leading-5 text-slate-500">{option.description}</span></button>)}
        </aside>
        <section className="min-w-0 rounded-2xl border border-slate-200/80 bg-white p-4 shadow-[0_1px_2px_rgba(15,23,42,0.03)] sm:p-5">
          <div className="flex flex-col gap-3 border-b border-slate-100 pb-4 sm:flex-row sm:items-center sm:justify-between">
            <div className="flex items-center gap-3"><span className="grid size-10 place-items-center rounded-xl bg-indigo-50 text-indigo-600"><FileBarChart size={18} /></span><div><h2 className="text-sm font-bold text-slate-900">{reportOptions.find((option) => option.id === report)?.label}</h2><p className="mt-1 text-[10px] text-slate-400">{formatNumber(data.data?.totalItems ?? 0)} total hasil · maksimum 100 ditampilkan</p></div></div>
            <button className="inline-flex h-9 items-center justify-center gap-2 rounded-lg border border-slate-200 px-3 text-xs font-semibold text-slate-600 hover:bg-slate-50 disabled:opacity-50" disabled={!data.data?.items.length} onClick={exportCsv} type="button"><Download size={14} /> Ekspor halaman CSV</button>
          </div>
          {downloadMessage && <p className="mt-3 rounded-lg bg-indigo-50 px-3 py-2 text-[11px] text-indigo-800" role="status">{downloadMessage}</p>}
          {data.isLoading && <LoadingState label="Menyiapkan laporan..." />}
          {data.isError && <ErrorState message={data.error.message} retry={() => void data.refetch()} />}
          {!data.isLoading && !data.isError && data.data?.items.length === 0 && <div className="py-12 text-center text-sm text-slate-500">Tidak ada data untuk laporan ini.</div>}
          {data.data?.items.length ? <div className="mt-3 overflow-x-auto">
            {report === "assets" && <table className="w-full min-w-[600px] text-left"><thead><tr className="border-b border-slate-100 text-[10px] font-bold uppercase tracking-wider text-slate-400"><th className="py-3 pr-4">Aset</th><th className="py-3 pr-4">Lokasi</th><th className="py-3 pr-4">Kondisi</th><th className="py-3">Garansi</th></tr></thead><tbody>{(data.data as PageResponse<Asset>).items.map((asset) => <tr className="border-b border-slate-50 last:border-0" key={asset.id}><td className="py-3 pr-4"><p className="text-xs font-semibold text-slate-800">{asset.name}</p><p className="mt-1 text-[10px] text-slate-400">{asset.assetTag}</p></td><td className="py-3 pr-4 text-xs text-slate-500">{asset.location ?? "—"}</td><td className="py-3 pr-4"><StatusBadge value={asset.condition} /></td><td className="py-3 text-xs text-slate-500">{formatDate(asset.warrantyExpiration)}</td></tr>)}</tbody></table>}
            {report === "maintenance-requests" && <table className="w-full min-w-[600px] text-left"><thead><tr className="border-b border-slate-100 text-[10px] font-bold uppercase tracking-wider text-slate-400"><th className="py-3 pr-4">Permintaan</th><th className="py-3 pr-4">Prioritas</th><th className="py-3 pr-4">Status</th><th className="py-3">Tanggal</th></tr></thead><tbody>{(data.data as PageResponse<MaintenanceRequest>).items.map((item) => <tr className="border-b border-slate-50 last:border-0" key={item.id}><td className="py-3 pr-4"><p className="text-xs font-semibold text-slate-800">{item.title}</p><p className="mt-1 text-[10px] text-slate-400">{item.category}</p></td><td className="py-3 pr-4 text-xs text-slate-600">{item.priority}</td><td className="py-3 pr-4"><StatusBadge value={item.status} /></td><td className="py-3 text-xs text-slate-500">{formatDate(item.submittedAt)}</td></tr>)}</tbody></table>}
            {report === "work-orders" && <table className="w-full min-w-[600px] text-left"><thead><tr className="border-b border-slate-100 text-[10px] font-bold uppercase tracking-wider text-slate-400"><th className="py-3 pr-4">Pekerjaan</th><th className="py-3 pr-4">Teknisi</th><th className="py-3 pr-4">Status</th><th className="py-3">Tenggat</th></tr></thead><tbody>{(data.data as PageResponse<WorkOrder>).items.map((item) => <tr className="border-b border-slate-50 last:border-0" key={item.id}><td className="py-3 pr-4"><p className="max-w-60 truncate text-xs font-semibold text-slate-800">{item.description}</p><p className="mt-1 font-mono text-[10px] text-slate-400">{item.id.slice(0, 8)}</p></td><td className="py-3 pr-4 text-xs text-slate-500">{item.assignments.map((person) => person.fullName).join(", ") || "Belum ditugaskan"}</td><td className="py-3 pr-4"><StatusBadge value={item.status} /></td><td className="py-3 text-xs text-slate-500">{formatDate(item.dueAt)}</td></tr>)}</tbody></table>}
          </div> : null}
          <p className="mt-4 border-t border-slate-100 pt-3 text-[10px] leading-5 text-slate-400">Ekspor CSV dibatasi pada halaman data yang dimuat saat ini. Untuk laporan lengkap, backend perlu menyediakan endpoint report/export yang berizin dan memiliki batas ukuran.</p>
        </section>
      </div>
    </>
  );
}
