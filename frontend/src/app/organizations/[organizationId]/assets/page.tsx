"use client";

import { ErrorState, LoadingState, PageHeading, StatusBadge, formatDate, formatNumber } from "@/components/page-ui";
import { apiRequest, ApiError } from "@/lib/api";
import type { Asset, PageResponse } from "@/lib/types";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Archive, Boxes, Plus, Search, X } from "lucide-react";
import { useParams } from "next/navigation";
import { useMemo, useState } from "react";
import type { FormEvent } from "react";

const statuses = ["ACTIVE", "UNDER_MAINTENANCE", "INACTIVE", "RETIRED"] as const;
const conditions = ["EXCELLENT", "GOOD", "FAIR", "POOR", "CRITICAL"] as const;

export default function AssetsPage() {
  const { organizationId } = useParams<{ organizationId: string }>();
  const queryClient = useQueryClient();
  const [query, setQuery] = useState("");
  const [status, setStatus] = useState("");
  const [createOpen, setCreateOpen] = useState(false);
  const [feedback, setFeedback] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const listQuery = useQuery({
    queryKey: ["assets", organizationId, query, status],
    queryFn: () => {
      const params = new URLSearchParams({ page: "0", size: "100", sort: "updatedAt", direction: "DESC" });
      if (query.trim()) params.set("query", query.trim());
      if (status) params.set("status", status);
      return apiRequest<PageResponse<Asset>>(`/organizations/${organizationId}/assets?${params}`);
    },
  });

  const createMutation = useMutation({
    mutationFn: (payload: Record<string, string | null>) =>
      apiRequest<Asset>(`/organizations/${organizationId}/assets`, {
        method: "POST",
        body: JSON.stringify(payload),
      }),
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: ["assets", organizationId] });
      setCreateOpen(false);
      setFeedback("Aset berhasil ditambahkan.");
      setError(null);
    },
    onError: (cause) => setError(cause instanceof ApiError ? cause.message : "Aset belum dapat disimpan."),
  });

  const archiveMutation = useMutation({
    mutationFn: (assetId: string) =>
      apiRequest<void>(`/organizations/${organizationId}/assets/${assetId}/archive`, { method: "POST" }),
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: ["assets", organizationId] });
      setFeedback("Aset berhasil diarsipkan.");
      setError(null);
    },
    onError: (cause) => setError(cause instanceof ApiError ? cause.message : "Aset belum dapat diarsipkan."),
  });

  const assets = useMemo(() => listQuery.data?.items ?? [], [listQuery.data]);

  function submitCreate(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const formData = new FormData(event.currentTarget);
    const payload = Object.fromEntries(formData.entries()) as Record<string, string>;
    createMutation.mutate({
      ...payload,
      purchaseDate: payload.purchaseDate || null,
      warrantyExpiration: payload.warrantyExpiration || null,
      category: payload.category || null,
      location: payload.location || null,
    });
  }

  return (
    <>
      <PageHeading
        eyebrow="Inventaris"
        title="Aset organisasi"
        description="Kelola identitas, kondisi, dan status operasional aset."
        action={
          <button className="inline-flex h-10 items-center gap-2 rounded-xl bg-indigo-600 px-4 text-xs font-semibold text-white shadow-sm shadow-indigo-200 hover:bg-indigo-700" onClick={() => { setCreateOpen(true); setError(null); }} type="button">
            <Plus size={16} /> Tambah aset
          </button>
        }
      />

      {(feedback || error) && (
        <div className={`mb-5 flex items-center justify-between rounded-xl px-4 py-3 text-sm ${error ? "border border-rose-200 bg-rose-50 text-rose-800" : "border border-emerald-200 bg-emerald-50 text-emerald-800"}`} role={error ? "alert" : "status"}>
          <span>{error ?? feedback}</span>
          <button aria-label="Tutup notifikasi" onClick={() => { setError(null); setFeedback(null); }} type="button"><X size={15} /></button>
        </div>
      )}

      <section className="rounded-2xl border border-slate-200/80 bg-white p-4 shadow-[0_1px_2px_rgba(15,23,42,0.03)] sm:p-5">
        <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
          <div className="relative w-full sm:max-w-sm">
            <Search className="absolute left-3 top-1/2 -translate-y-1/2 text-slate-400" size={16} />
            <input className="h-10 w-full rounded-xl border border-slate-200 bg-white pl-9 pr-3 text-xs outline-none focus:border-indigo-400 focus:ring-4 focus:ring-indigo-100" onChange={(event) => setQuery(event.target.value)} placeholder="Cari nama atau tag aset..." value={query} />
          </div>
          <select aria-label="Filter status" className="h-10 rounded-xl border border-slate-200 bg-white px-3 text-xs text-slate-600 outline-none focus:border-indigo-400" onChange={(event) => setStatus(event.target.value)} value={status}>
            <option value="">Semua status</option>
            {statuses.map((value) => <option key={value} value={value}>{value.replaceAll("_", " ")}</option>)}
          </select>
        </div>
        <div className="mt-5 flex items-center justify-between border-t border-slate-100 pt-4">
          <p className="text-xs text-slate-500"><span className="font-bold text-slate-800">{formatNumber(listQuery.data?.totalItems ?? 0)}</span> aset ditemukan</p>
          <p className="text-[10px] text-slate-400">Maksimal 100 hasil terbaru per tampilan</p>
        </div>

        {listQuery.isLoading ? <LoadingState label="Memuat inventaris..." /> : null}
        {listQuery.isError ? <ErrorState message={listQuery.error.message} retry={() => void listQuery.refetch()} /> : null}
        {!listQuery.isLoading && !listQuery.isError && assets.length === 0 ? (
          <div className="py-8 text-center">
            <Boxes className="mx-auto text-slate-300" size={28} />
            <p className="mt-3 text-sm font-semibold text-slate-700">Tidak ada aset yang cocok</p>
            <p className="mt-1 text-xs text-slate-400">Ubah filter atau tambahkan aset pertama organisasi.</p>
          </div>
        ) : null}
        {assets.length > 0 && (
          <div className="mt-2 overflow-x-auto">
            <table className="w-full min-w-[760px] text-left">
              <thead>
                <tr className="border-b border-slate-100 text-[10px] font-bold uppercase tracking-wider text-slate-400">
                  <th className="py-3 pr-4">Aset</th><th className="py-3 pr-4">Lokasi</th><th className="py-3 pr-4">Kondisi</th><th className="py-3 pr-4">Status</th><th className="py-3 pr-4">Garansi s.d.</th><th className="py-3 text-right">Aksi</th>
                </tr>
              </thead>
              <tbody>
                {assets.map((asset) => (
                  <tr className="border-b border-slate-50 last:border-0 hover:bg-slate-50/60" key={asset.id}>
                    <td className="py-3.5 pr-4">
                      <p className="text-xs font-bold text-slate-800">{asset.name}</p>
                      <p className="mt-1 text-[10px] text-slate-400">{asset.assetTag}{asset.category ? ` · ${asset.category}` : ""}</p>
                    </td>
                    <td className="py-3.5 pr-4 text-xs text-slate-600">{asset.location ?? "—"}</td>
                    <td className="py-3.5 pr-4"><StatusBadge value={asset.condition} /></td>
                    <td className="py-3.5 pr-4"><StatusBadge value={asset.status} /></td>
                    <td className="py-3.5 pr-4 text-xs text-slate-500">{formatDate(asset.warrantyExpiration)}</td>
                    <td className="py-3.5 text-right">
                      {asset.status !== "RETIRED" && (
                        <button aria-label={`Arsipkan ${asset.name}`} className="rounded-lg p-2 text-slate-400 hover:bg-rose-50 hover:text-rose-600 disabled:opacity-50" disabled={archiveMutation.isPending} onClick={() => {
                          if (window.confirm(`Arsipkan aset ${asset.name}?`)) archiveMutation.mutate(asset.id);
                        }} title="Arsipkan aset" type="button">
                          <Archive size={15} />
                        </button>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>

      {createOpen && (
        <div className="fixed inset-0 z-50 grid place-items-center overflow-y-auto bg-slate-950/40 p-4 backdrop-blur-sm">
          <section aria-labelledby="create-asset-title" aria-modal="true" className="my-auto w-full max-w-xl rounded-2xl bg-white p-5 shadow-xl sm:p-7" role="dialog">
            <div className="flex items-start justify-between">
              <div><p className="text-[10px] font-bold uppercase tracking-[0.15em] text-indigo-600">Inventaris</p><h2 className="mt-1 text-xl font-bold text-slate-950" id="create-asset-title">Tambah aset</h2></div>
              <button aria-label="Tutup" className="rounded-lg p-2 text-slate-400 hover:bg-slate-100" onClick={() => setCreateOpen(false)} type="button"><X size={18} /></button>
            </div>
            <form className="mt-6 grid gap-4 sm:grid-cols-2" onSubmit={submitCreate}>
              <Field label="Tag aset" name="assetTag" placeholder="AST-001" required />
              <Field label="Nama aset" name="name" placeholder="Pompa utama" required />
              <Field label="Kategori" name="category" placeholder="Mesin" />
              <Field label="Lokasi" name="location" placeholder="Gedung A" />
              <label className="block"><span className="mb-1.5 block text-xs font-semibold text-slate-700">Kondisi</span><select className="h-10 w-full rounded-lg border border-slate-200 px-3 text-xs" name="condition" defaultValue="GOOD">{conditions.map((value) => <option key={value} value={value}>{value}</option>)}</select></label>
              <label className="block"><span className="mb-1.5 block text-xs font-semibold text-slate-700">Status</span><select className="h-10 w-full rounded-lg border border-slate-200 px-3 text-xs" name="status" defaultValue="ACTIVE">{statuses.map((value) => <option key={value} value={value}>{value}</option>)}</select></label>
              <label className="block"><span className="mb-1.5 block text-xs font-semibold text-slate-700">Tanggal pembelian</span><input className="h-10 w-full rounded-lg border border-slate-200 px-3 text-xs" name="purchaseDate" type="date" /></label>
              <label className="block"><span className="mb-1.5 block text-xs font-semibold text-slate-700">Garansi sampai</span><input className="h-10 w-full rounded-lg border border-slate-200 px-3 text-xs" name="warrantyExpiration" type="date" /></label>
              {createMutation.isError && <p className="sm:col-span-2 text-xs text-rose-600">{createMutation.error.message}</p>}
              <div className="mt-2 flex justify-end gap-2 sm:col-span-2">
                <button className="h-10 rounded-lg border border-slate-200 px-4 text-xs font-semibold text-slate-600" onClick={() => setCreateOpen(false)} type="button">Batal</button>
                <button className="h-10 rounded-lg bg-indigo-600 px-4 text-xs font-semibold text-white disabled:opacity-60" disabled={createMutation.isPending} type="submit">{createMutation.isPending ? "Menyimpan..." : "Simpan aset"}</button>
              </div>
            </form>
          </section>
        </div>
      )}
    </>
  );
}

function Field({ label, name, placeholder, required }: { label: string; name: string; placeholder?: string; required?: boolean }) {
  return (
    <label className="block">
      <span className="mb-1.5 block text-xs font-semibold text-slate-700">{label}</span>
      <input className="h-10 w-full rounded-lg border border-slate-200 px-3 text-xs outline-none focus:border-indigo-400 focus:ring-4 focus:ring-indigo-100" name={name} placeholder={placeholder} required={required} />
    </label>
  );
}
