"use client";

import { ErrorState, LoadingState, PageHeading, StatusBadge, formatDate, formatNumber } from "@/components/page-ui";
import { apiRequest, ApiError } from "@/lib/api";
import type { MaintenanceRequest, OrganizationMember, PageResponse, WorkOrder } from "@/lib/types";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { ClipboardCheck, Plus, Users, X } from "lucide-react";
import { useParams } from "next/navigation";
import { useState } from "react";
import type { FormEvent } from "react";

const transitionActions: Record<WorkOrder["status"], Array<{ label: string; target: WorkOrder["status"]; needsReason?: boolean }>> = {
  OPEN: [{ label: "Batalkan", target: "CANCELLED", needsReason: true }],
  ASSIGNED: [{ label: "Mulai pekerjaan", target: "IN_PROGRESS" }, { label: "Batalkan", target: "CANCELLED", needsReason: true }],
  IN_PROGRESS: [{ label: "Kirim verifikasi", target: "PENDING_VERIFICATION", needsReason: true }, { label: "Batalkan", target: "CANCELLED", needsReason: true }],
  PENDING_VERIFICATION: [{ label: "Selesaikan", target: "COMPLETED", needsReason: true }, { label: "Kembalikan", target: "IN_PROGRESS", needsReason: true }],
  COMPLETED: [],
  CANCELLED: [],
};

export default function WorkOrdersPage() {
  const { organizationId } = useParams<{ organizationId: string }>();
  const queryClient = useQueryClient();
  const base = `/organizations/${organizationId}/work-orders`;
  const [createOpen, setCreateOpen] = useState(false);
  const [assignmentTarget, setAssignmentTarget] = useState<WorkOrder | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const workOrders = useQuery({
    queryKey: ["work-orders", organizationId],
    queryFn: () => apiRequest<PageResponse<WorkOrder>>(`${base}?page=0&size=100`),
  });
  const requests = useQuery({
    queryKey: ["maintenance-requests", organizationId],
    queryFn: () => apiRequest<PageResponse<MaintenanceRequest>>(`/organizations/${organizationId}/maintenance-requests?page=0&size=100`),
  });
  const members = useQuery({
    queryKey: ["members", organizationId],
    queryFn: () => apiRequest<PageResponse<OrganizationMember>>(`/organizations/${organizationId}/members?page=0&size=100`),
  });

  const refresh = async () => {
    await queryClient.invalidateQueries({ queryKey: ["work-orders", organizationId] });
    await queryClient.invalidateQueries({ queryKey: ["maintenance-requests", organizationId] });
    await queryClient.invalidateQueries({ queryKey: ["overview", organizationId] });
  };
  const create = useMutation({
    mutationFn: (payload: object) => apiRequest<WorkOrder>(base, { method: "POST", body: JSON.stringify(payload) }),
    onSuccess: async () => { await refresh(); setCreateOpen(false); setNotice("Work order berhasil dibuat."); setError(null); },
    onError: (cause) => setError(cause instanceof ApiError ? cause.message : "Work order belum dapat dibuat."),
  });
  const assign = useMutation({
    mutationFn: ({ workOrderId, technicianMemberIds }: { workOrderId: string; technicianMemberIds: string[] }) =>
      apiRequest<WorkOrder>(`${base}/${workOrderId}/assignments`, { method: "PUT", body: JSON.stringify({ technicianMemberIds }) }),
    onSuccess: async () => { await refresh(); setAssignmentTarget(null); setNotice("Penugasan teknisi diperbarui."); setError(null); },
    onError: (cause) => setError(cause instanceof ApiError ? cause.message : "Penugasan belum dapat diperbarui."),
  });
  const transition = useMutation({
    mutationFn: ({ order, targetStatus, reason }: { order: WorkOrder; targetStatus: WorkOrder["status"]; reason?: string }) =>
      apiRequest<WorkOrder>(`${base}/${order.id}/transitions`, {
        method: "POST",
        body: JSON.stringify({ targetStatus, expectedVersion: order.version, reason }),
      }),
    onSuccess: async () => { await refresh(); setNotice("Status work order diperbarui."); setError(null); },
    onError: (cause) => setError(cause instanceof ApiError ? cause.message : "Status work order belum dapat diubah."),
  });

  function submitCreate(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const data = new FormData(event.currentTarget);
    create.mutate({
      maintenanceRequestId: String(data.get("maintenanceRequestId")),
      description: String(data.get("description") ?? "").trim(),
      dueAt: data.get("dueAt") ? `${String(data.get("dueAt"))}T23:59:00Z` : null,
    });
  }

  function doTransition(order: WorkOrder, action: { label: string; target: WorkOrder["status"]; needsReason?: boolean }) {
    let reason: string | undefined;
    if (action.needsReason) {
      reason = window.prompt(action.target === "CANCELLED" ? "Tuliskan alasan pembatalan:" : "Tambahkan catatan pekerjaan:") ?? undefined;
      if (!reason?.trim()) return;
    }
    transition.mutate({ order, targetStatus: action.target, reason });
  }

  return (
    <>
      <PageHeading eyebrow="Pelaksanaan" title="Work orders" description="Tetapkan teknisi, pantau progres, dan kirim pekerjaan untuk diverifikasi." action={<button className="inline-flex h-10 items-center gap-2 rounded-xl bg-indigo-600 px-4 text-xs font-semibold text-white hover:bg-indigo-700" onClick={() => { setCreateOpen(true); setError(null); }} type="button"><Plus size={16} /> Buat work order</button>} />
      {(notice || error) && <div className={`mb-5 flex items-center justify-between rounded-xl px-4 py-3 text-sm ${error ? "border border-rose-200 bg-rose-50 text-rose-800" : "border border-emerald-200 bg-emerald-50 text-emerald-800"}`} role={error ? "alert" : "status"}><span>{error ?? notice}</span><button aria-label="Tutup notifikasi" onClick={() => { setError(null); setNotice(null); }} type="button"><X size={15} /></button></div>}
      <section className="rounded-2xl border border-slate-200/80 bg-white p-4 shadow-[0_1px_2px_rgba(15,23,42,0.03)] sm:p-5">
        <div className="flex items-center justify-between border-b border-slate-100 pb-4"><div><h2 className="text-sm font-bold text-slate-900">Daftar pekerjaan</h2><p className="mt-1 text-xs text-slate-400">Sumber data API tenant</p></div><span className="text-xs text-slate-500">{formatNumber(workOrders.data?.totalItems ?? 0)} total</span></div>
        {workOrders.isLoading && <LoadingState label="Memuat work order..." />}
        {workOrders.isError && <ErrorState message={workOrders.error.message} retry={() => void workOrders.refetch()} />}
        {!workOrders.isLoading && !workOrders.isError && workOrders.data?.items.length === 0 && <div className="py-12 text-center"><ClipboardCheck className="mx-auto text-slate-300" size={28} /><p className="mt-3 text-sm font-semibold text-slate-700">Belum ada work order</p><p className="mt-1 text-xs text-slate-400">Buat pekerjaan dari permintaan yang sudah disetujui.</p></div>}
        {(workOrders.data?.items.length ?? 0) > 0 && <div className="mt-2 space-y-3">
          {workOrders.data?.items.map((order) => <article className="rounded-xl border border-slate-100 p-4 transition hover:border-slate-200" key={order.id}>
            <div className="flex flex-col gap-4 lg:flex-row lg:items-start lg:justify-between">
              <div className="min-w-0 flex-1">
                <div className="flex flex-wrap items-center gap-2"><span className="font-mono text-[10px] text-slate-400">WO-{order.id.slice(0, 8).toUpperCase()}</span><StatusBadge value={order.status} /><StatusBadge value={order.priority} /></div>
                <h3 className="mt-2 text-sm font-bold text-slate-900">{order.description}</h3>
                <p className="mt-1 text-[11px] text-slate-500">Request {order.maintenanceRequestId.slice(0, 8)} · Tenggat {formatDate(order.dueAt)}</p>
                {order.completionNotes && <p className="mt-2 rounded-lg bg-slate-50 px-3 py-2 text-xs text-slate-600">{order.completionNotes}</p>}
                <div className="mt-3 flex flex-wrap gap-2">{order.assignments.length ? order.assignments.map((person) => <span className="inline-flex items-center gap-1.5 rounded-full bg-indigo-50 px-2.5 py-1 text-[10px] font-semibold text-indigo-700" key={person.memberId}><Users size={11} />{person.fullName}</span>) : <span className="text-[10px] text-slate-400">Belum ada teknisi</span>}</div>
              </div>
              <div className="flex flex-wrap gap-2 lg:max-w-[300px] lg:justify-end">
                {(order.status === "OPEN" || order.status === "ASSIGNED") && <button className="h-8 rounded-lg border border-slate-200 px-3 text-[10px] font-bold text-slate-600 hover:bg-slate-50" onClick={() => setAssignmentTarget(order)} type="button">Atur teknisi</button>}
                {transitionActions[order.status].map((action) => <button className={`h-8 rounded-lg px-3 text-[10px] font-bold ${action.target === "CANCELLED" ? "border border-rose-200 text-rose-600 hover:bg-rose-50" : "bg-indigo-600 text-white hover:bg-indigo-700"}`} disabled={transition.isPending} key={action.target} onClick={() => doTransition(order, action)} type="button">{action.label}</button>)}
              </div>
            </div>
          </article>)}
        </div>}
      </section>

      {createOpen && <Modal title="Buat work order" onClose={() => setCreateOpen(false)}><form className="space-y-4" onSubmit={submitCreate}>
        <label className="block"><span className="mb-1.5 block text-xs font-semibold text-slate-700">Permintaan disetujui</span><select className="h-10 w-full rounded-lg border border-slate-200 px-3 text-xs" name="maintenanceRequestId" required defaultValue=""><option disabled value="">Pilih permintaan...</option>{(requests.data?.items ?? []).filter((item) => item.status === "APPROVED").map((item) => <option key={item.id} value={item.id}>{item.title} · {item.priority}</option>)}</select></label>
        <label className="block"><span className="mb-1.5 block text-xs font-semibold text-slate-700">Deskripsi pekerjaan</span><textarea className="min-h-24 w-full rounded-lg border border-slate-200 p-3 text-xs" maxLength={5000} name="description" required /></label>
        <label className="block"><span className="mb-1.5 block text-xs font-semibold text-slate-700">Tenggat (opsional)</span><input className="h-10 w-full rounded-lg border border-slate-200 px-3 text-xs" name="dueAt" type="date" /></label>
        {create.isError && <p className="text-xs text-rose-600">{create.error.message}</p>}<ModalActions onCancel={() => setCreateOpen(false)} pending={create.isPending} submitLabel="Buat work order" />
      </form></Modal>}

      {assignmentTarget && <Modal title="Atur teknisi" onClose={() => setAssignmentTarget(null)}><AssignmentForm order={assignmentTarget} members={members.data?.items ?? []} pending={assign.isPending} error={assign.isError ? assign.error.message : null} onCancel={() => setAssignmentTarget(null)} onSubmit={(technicianMemberIds) => assign.mutate({ workOrderId: assignmentTarget.id, technicianMemberIds })} /></Modal>}
    </>
  );
}

function AssignmentForm({ order, members, pending, error, onCancel, onSubmit }: { order: WorkOrder; members: OrganizationMember[]; pending: boolean; error: string | null; onCancel: () => void; onSubmit: (ids: string[]) => void }) {
  const technicians = members.filter((member) => member.roleCode === "TECHNICIAN");
  return <form className="space-y-4" onSubmit={(event) => { event.preventDefault(); const form = new FormData(event.currentTarget); onSubmit(form.getAll("technician").map(String)); }}>
    <p className="text-xs leading-5 text-slate-500">Pilih teknisi aktif untuk pekerjaan {order.id.slice(0, 8)}. Assignment sebelumnya yang tidak dipilih akan dilepas.</p>
    <div className="max-h-64 space-y-2 overflow-y-auto rounded-xl border border-slate-100 p-3">
      {technicians.length === 0 ? <p className="py-4 text-center text-xs text-slate-500">Tidak ada teknisi yang tersedia.</p> : technicians.map((member) => <label className="flex cursor-pointer items-center gap-3 rounded-lg px-2 py-2 hover:bg-slate-50" key={member.id}><input className="size-4 accent-indigo-600" defaultChecked={order.assignments.some((assignment) => assignment.memberId === member.id)} name="technician" type="checkbox" value={member.id} /><span><span className="block text-xs font-semibold text-slate-800">{member.fullName}</span><span className="text-[10px] text-slate-400">{member.email}</span></span></label>)}
    </div>
    {error && <p className="text-xs text-rose-600">{error}</p>}<ModalActions onCancel={onCancel} pending={pending} submitLabel="Simpan penugasan" />
  </form>;
}

function Modal({ title, children, onClose }: { title: string; children: React.ReactNode; onClose: () => void }) {
  return <div className="fixed inset-0 z-50 grid place-items-center overflow-y-auto bg-slate-950/40 p-4 backdrop-blur-sm"><section aria-modal="true" className="my-auto w-full max-w-xl rounded-2xl bg-white p-5 shadow-xl sm:p-7" role="dialog"><div className="mb-6 flex items-start justify-between"><div><p className="text-[10px] font-bold uppercase tracking-[0.15em] text-indigo-600">Work orders</p><h2 className="mt-1 text-xl font-bold text-slate-950">{title}</h2></div><button aria-label="Tutup" className="rounded-lg p-2 text-slate-400 hover:bg-slate-100" onClick={onClose} type="button"><X size={18} /></button></div>{children}</section></div>;
}
function ModalActions({ onCancel, pending, submitLabel }: { onCancel: () => void; pending: boolean; submitLabel: string }) {
  return <div className="mt-5 flex justify-end gap-2"><button className="h-10 rounded-lg border border-slate-200 px-4 text-xs font-semibold text-slate-600" onClick={onCancel} type="button">Batal</button><button className="h-10 rounded-lg bg-indigo-600 px-4 text-xs font-semibold text-white disabled:opacity-60" disabled={pending} type="submit">{pending ? "Menyimpan..." : submitLabel}</button></div>;
}
