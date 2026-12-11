"use client";

import { ErrorState, LoadingState, PageHeading, StatusBadge, formatDate, formatNumber } from "@/components/page-ui";
import { apiRequest, ApiError } from "@/lib/api";
import type { Asset, MaintenanceRequest, PageResponse } from "@/lib/types";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Check, ClipboardList, MessageSquare, Plus, Search, X } from "lucide-react";
import { useParams } from "next/navigation";
import { useState } from "react";
import type { FormEvent } from "react";

const priorities = ["LOW", "MEDIUM", "HIGH", "CRITICAL"] as const;
const statuses = ["SUBMITTED", "UNDER_REVIEW", "APPROVED", "REJECTED", "IN_PROGRESS", "RESOLVED", "CLOSED"] as const;

export default function MaintenanceRequestsPage() {
  const { organizationId } = useParams<{ organizationId: string }>();
  const queryClient = useQueryClient();
  const [query, setQuery] = useState("");
  const [statusFilter, setStatusFilter] = useState("");
  const [createOpen, setCreateOpen] = useState(false);
  const [commentTarget, setCommentTarget] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const base = `/organizations/${organizationId}/maintenance-requests`;
  const requests = useQuery({
    queryKey: ["maintenance-requests", organizationId],
    queryFn: () => apiRequest<PageResponse<MaintenanceRequest>>(`${base}?page=0&size=100`),
  });
  const assets = useQuery({
    queryKey: ["assets", organizationId],
    queryFn: () => apiRequest<PageResponse<Asset>>(`/organizations/${organizationId}/assets?page=0&size=100`),
  });

  const invalidate = async () => {
    await queryClient.invalidateQueries({ queryKey: ["maintenance-requests", organizationId] });
    await queryClient.invalidateQueries({ queryKey: ["overview", organizationId] });
  };
  const createRequest = useMutation({
    mutationFn: (payload: object) =>
      apiRequest<MaintenanceRequest>(base, { method: "POST", body: JSON.stringify(payload) }),
    onSuccess: async () => {
      await invalidate();
      setCreateOpen(false);
      setNotice("Permintaan maintenance berhasil diajukan.");
      setError(null);
    },
    onError: (cause) => setError(cause instanceof ApiError ? cause.message : "Permintaan belum dapat disimpan."),
  });
  const decision = useMutation({
    mutationFn: ({ requestId, action, expectedVersion, reason }: { requestId: string; action: "review" | "approve" | "reject"; expectedVersion: number; reason?: string }) =>
      apiRequest<MaintenanceRequest>(`${base}/${requestId}/${action}`, {
        method: "POST",
        body: JSON.stringify({ expectedVersion, reason }),
      }),
    onSuccess: async (_, variables) => {
      await invalidate();
      setNotice(variables.action === "review" ? "Permintaan masuk tahap peninjauan." : variables.action === "approve" ? "Permintaan disetujui." : "Permintaan ditolak.");
      setError(null);
    },
    onError: (cause) => setError(cause instanceof ApiError ? cause.message : "Status permintaan belum dapat diubah."),
  });
  const addComment = useMutation({
    mutationFn: ({ requestId, body }: { requestId: string; body: string }) =>
      apiRequest<void>(`${base}/${requestId}/comments`, { method: "POST", body: JSON.stringify({ body }) }),
    onSuccess: () => {
      setCommentTarget(null);
      setNotice("Komentar berhasil ditambahkan.");
      setError(null);
    },
    onError: (cause) => setError(cause instanceof ApiError ? cause.message : "Komentar belum dapat ditambahkan."),
  });

  const allRequests = requests.data?.items ?? [];
  const filtered = allRequests.filter((request) => {
    const matchesText = !query || `${request.title} ${request.category} ${request.description}`.toLowerCase().includes(query.toLowerCase());
    const matchesStatus = !statusFilter || request.status === statusFilter;
    return matchesText && matchesStatus;
  });

  function submitCreate(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const formData = new FormData(event.currentTarget);
    const assetId = String(formData.get("assetId") ?? "");
    createRequest.mutate({
      title: String(formData.get("title") ?? "").trim(),
      description: String(formData.get("description") ?? "").trim(),
      category: String(formData.get("category") ?? "").trim(),
      priority: String(formData.get("priority") ?? "MEDIUM"),
      assetId: assetId || null,
    });
  }

  function handleDecision(request: MaintenanceRequest, action: "review" | "approve" | "reject") {
    let reason: string | undefined;
    if (action === "reject") {
      reason = window.prompt("Tuliskan alasan penolakan:") ?? undefined;
      if (!reason?.trim()) return;
    }
    decision.mutate({ requestId: request.id, action, expectedVersion: request.version, reason });
  }

  return (
    <>
      <PageHeading
        eyebrow="Maintenance"
        title="Permintaan pemeliharaan"
        description="Ajukan masalah, tinjau prioritas, dan ikuti perubahan status permintaan."
        action={<button className="inline-flex h-10 items-center gap-2 rounded-xl bg-indigo-600 px-4 text-xs font-semibold text-white hover:bg-indigo-700" onClick={() => { setCreateOpen(true); setError(null); }} type="button"><Plus size={16} /> Buat permintaan</button>}
      />
      {(notice || error) && <div className={`mb-5 flex items-center justify-between rounded-xl px-4 py-3 text-sm ${error ? "border border-rose-200 bg-rose-50 text-rose-800" : "border border-emerald-200 bg-emerald-50 text-emerald-800"}`} role={error ? "alert" : "status"}><span>{error ?? notice}</span><button aria-label="Tutup notifikasi" onClick={() => { setError(null); setNotice(null); }} type="button"><X size={15} /></button></div>}

      <section className="rounded-2xl border border-slate-200/80 bg-white p-4 shadow-[0_1px_2px_rgba(15,23,42,0.03)] sm:p-5">
        <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
          <div className="relative w-full sm:max-w-sm"><Search className="absolute left-3 top-1/2 -translate-y-1/2 text-slate-400" size={16} /><input className="h-10 w-full rounded-xl border border-slate-200 pl-9 pr-3 text-xs outline-none focus:border-indigo-400 focus:ring-4 focus:ring-indigo-100" onChange={(event) => setQuery(event.target.value)} placeholder="Cari permintaan..." value={query} /></div>
          <select aria-label="Filter status" className="h-10 rounded-xl border border-slate-200 bg-white px-3 text-xs text-slate-600" onChange={(event) => setStatusFilter(event.target.value)} value={statusFilter}><option value="">Semua status</option>{statuses.map((status) => <option key={status} value={status}>{status.replaceAll("_", " ")}</option>)}</select>
        </div>
        <div className="mt-4 flex items-center justify-between border-t border-slate-100 pt-4 text-xs text-slate-500"><span><strong className="text-slate-800">{formatNumber(requests.data?.totalItems ?? 0)}</strong> total permintaan</span><span className="text-[10px] text-slate-400">Maksimal 100 hasil terbaru</span></div>
        {requests.isLoading && <LoadingState label="Memuat permintaan..." />}
        {requests.isError && <ErrorState message={requests.error.message} retry={() => void requests.refetch()} />}
        {!requests.isLoading && !requests.isError && filtered.length === 0 && <div className="py-12 text-center"><ClipboardList className="mx-auto text-slate-300" size={28} /><p className="mt-3 text-sm font-semibold text-slate-700">Belum ada permintaan yang cocok</p><p className="mt-1 text-xs text-slate-400">Coba ubah pencarian atau buat permintaan baru.</p></div>}
        {filtered.length > 0 && <div className="mt-2 overflow-x-auto"><table className="w-full min-w-[820px] text-left"><thead><tr className="border-b border-slate-100 text-[10px] font-bold uppercase tracking-wider text-slate-400"><th className="py-3 pr-4">Permintaan</th><th className="py-3 pr-4">Aset / kategori</th><th className="py-3 pr-4">Prioritas</th><th className="py-3 pr-4">Status</th><th className="py-3 pr-4">Diajukan</th><th className="py-3 text-right">Tindakan</th></tr></thead><tbody>
          {filtered.map((request) => {
            const assetName = assets.data?.items.find((asset) => asset.id === request.assetId)?.name;
            return <tr className="border-b border-slate-50 last:border-0" key={request.id}>
              <td className="py-3.5 pr-4"><p className="max-w-60 truncate text-xs font-bold text-slate-800">{request.title}</p><p className="mt-1 max-w-60 truncate text-[10px] text-slate-400">{request.description}</p></td>
              <td className="py-3.5 pr-4"><p className="text-xs text-slate-600">{assetName ?? request.category}</p><p className="mt-1 text-[10px] text-slate-400">{assetName ? request.category : "Kategori"}</p></td>
              <td className="py-3.5 pr-4 text-xs font-semibold text-slate-600">{request.priority}</td>
              <td className="py-3.5 pr-4"><StatusBadge value={request.status} /></td>
              <td className="py-3.5 pr-4 text-xs text-slate-500">{formatDate(request.submittedAt)}</td>
              <td className="py-3.5 text-right"><div className="flex justify-end gap-1">
                {request.status === "SUBMITTED" && <button className="rounded-lg px-2 py-1.5 text-[10px] font-bold text-indigo-600 hover:bg-indigo-50 disabled:opacity-50" disabled={decision.isPending} onClick={() => handleDecision(request, "review")} type="button">Tinjau</button>}
                {request.status === "UNDER_REVIEW" && <><button aria-label="Setujui permintaan" className="rounded-lg p-2 text-emerald-600 hover:bg-emerald-50 disabled:opacity-50" disabled={decision.isPending} onClick={() => handleDecision(request, "approve")} title="Setujui" type="button"><Check size={15} /></button><button className="rounded-lg px-2 py-1.5 text-[10px] font-bold text-rose-600 hover:bg-rose-50 disabled:opacity-50" disabled={decision.isPending} onClick={() => handleDecision(request, "reject")} type="button">Tolak</button></>}
                <button aria-label="Tambah komentar" className="rounded-lg p-2 text-slate-400 hover:bg-slate-100 hover:text-indigo-600" onClick={() => { setCommentTarget(request.id); setError(null); }} title="Tambah komentar" type="button"><MessageSquare size={15} /></button>
              </div></td>
            </tr>;
          })}
        </tbody></table></div>}
      </section>

      {createOpen && <Modal title="Ajukan permintaan" onClose={() => setCreateOpen(false)}>
        <form className="space-y-4" onSubmit={submitCreate}>
          <TextField label="Judul" name="title" placeholder="Contoh: Kebocoran pada pompa" required />
          <label className="block"><span className="mb-1.5 block text-xs font-semibold text-slate-700">Deskripsi</span><textarea className="min-h-24 w-full rounded-lg border border-slate-200 p-3 text-xs outline-none focus:border-indigo-400 focus:ring-4 focus:ring-indigo-100" maxLength={5000} name="description" placeholder="Jelaskan masalah dan dampaknya..." required /></label>
          <div className="grid gap-3 sm:grid-cols-2"><TextField label="Kategori" name="category" placeholder="Elektrikal, HVAC..." required /><SelectField label="Prioritas" name="priority" values={priorities} /></div>
          <label className="block"><span className="mb-1.5 block text-xs font-semibold text-slate-700">Aset terkait (opsional)</span><select className="h-10 w-full rounded-lg border border-slate-200 px-3 text-xs" name="assetId" defaultValue=""><option value="">Tidak memilih aset</option>{(assets.data?.items ?? []).map((asset) => <option key={asset.id} value={asset.id}>{asset.assetTag} — {asset.name}</option>)}</select></label>
          {createRequest.isError && <p className="text-xs text-rose-600">{createRequest.error.message}</p>}
          <ModalActions onCancel={() => setCreateOpen(false)} pending={createRequest.isPending} submitLabel="Kirim permintaan" />
        </form>
      </Modal>}

      {commentTarget && <Modal title="Tambah komentar" onClose={() => setCommentTarget(null)}>
        <form className="space-y-4" onSubmit={(event) => { event.preventDefault(); const body = String(new FormData(event.currentTarget).get("body") ?? "").trim(); if (body) addComment.mutate({ requestId: commentTarget, body }); }}>
          <label className="block"><span className="mb-1.5 block text-xs font-semibold text-slate-700">Komentar</span><textarea className="min-h-28 w-full rounded-lg border border-slate-200 p-3 text-xs outline-none focus:border-indigo-400 focus:ring-4 focus:ring-indigo-100" maxLength={4000} name="body" placeholder="Tambahkan konteks atau pembaruan..." required /></label>
          {addComment.isError && <p className="text-xs text-rose-600">{addComment.error.message}</p>}
          <ModalActions onCancel={() => setCommentTarget(null)} pending={addComment.isPending} submitLabel="Kirim komentar" />
        </form>
      </Modal>}
    </>
  );
}

function Modal({ title, children, onClose }: { title: string; children: React.ReactNode; onClose: () => void }) {
  return <div className="fixed inset-0 z-50 grid place-items-center overflow-y-auto bg-slate-950/40 p-4 backdrop-blur-sm"><section aria-modal="true" className="my-auto w-full max-w-xl rounded-2xl bg-white p-5 shadow-xl sm:p-7" role="dialog"><div className="mb-6 flex items-start justify-between"><div><p className="text-[10px] font-bold uppercase tracking-[0.15em] text-indigo-600">Maintenance</p><h2 className="mt-1 text-xl font-bold text-slate-950">{title}</h2></div><button aria-label="Tutup" className="rounded-lg p-2 text-slate-400 hover:bg-slate-100" onClick={onClose} type="button"><X size={18} /></button></div>{children}</section></div>;
}
function TextField({ label, name, placeholder, required }: { label: string; name: string; placeholder?: string; required?: boolean }) {
  return <label className="block"><span className="mb-1.5 block text-xs font-semibold text-slate-700">{label}</span><input className="h-10 w-full rounded-lg border border-slate-200 px-3 text-xs outline-none focus:border-indigo-400 focus:ring-4 focus:ring-indigo-100" maxLength={180} name={name} placeholder={placeholder} required={required} /></label>;
}
function SelectField({ label, name, values }: { label: string; name: string; values: readonly string[] }) {
  return <label className="block"><span className="mb-1.5 block text-xs font-semibold text-slate-700">{label}</span><select className="h-10 w-full rounded-lg border border-slate-200 px-3 text-xs" name={name} defaultValue="MEDIUM">{values.map((value) => <option key={value} value={value}>{value}</option>)}</select></label>;
}
function ModalActions({ onCancel, pending, submitLabel }: { onCancel: () => void; pending: boolean; submitLabel: string }) {
  return <div className="mt-5 flex justify-end gap-2"><button className="h-10 rounded-lg border border-slate-200 px-4 text-xs font-semibold text-slate-600" onClick={onCancel} type="button">Batal</button><button className="h-10 rounded-lg bg-indigo-600 px-4 text-xs font-semibold text-white disabled:opacity-60" disabled={pending} type="submit">{pending ? "Mengirim..." : submitLabel}</button></div>;
}
