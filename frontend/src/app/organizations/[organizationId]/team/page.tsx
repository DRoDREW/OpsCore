"use client";

import { ErrorState, LoadingState, PageHeading, formatDate, formatNumber } from "@/components/page-ui";
import { apiRequest, ApiError } from "@/lib/api";
import type { OrganizationMember, PageResponse } from "@/lib/types";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { MailPlus, Shield, UserRound, UserRoundX, X } from "lucide-react";
import { useParams } from "next/navigation";
import { useState } from "react";
import type { FormEvent } from "react";

const roles = ["ORG_ADMIN", "OPERATIONS_MANAGER", "SUPERVISOR", "TECHNICIAN", "AUDITOR"] as const;
const roleLabels: Record<string, string> = {
  ORG_ADMIN: "Administrator",
  OPERATIONS_MANAGER: "Operations Manager",
  SUPERVISOR: "Supervisor",
  TECHNICIAN: "Technician",
  AUDITOR: "Auditor",
};

export default function TeamPage() {
  const { organizationId } = useParams<{ organizationId: string }>();
  const queryClient = useQueryClient();
  const [inviteOpen, setInviteOpen] = useState(false);
  const [notice, setNotice] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const members = useQuery({
    queryKey: ["members", organizationId],
    queryFn: () => apiRequest<PageResponse<OrganizationMember>>(`/organizations/${organizationId}/members?page=0&size=100`),
  });
  const invalidate = async () => {
    await queryClient.invalidateQueries({ queryKey: ["members", organizationId] });
  };
  const invite = useMutation({
    mutationFn: (payload: { email: string; roleCode: string }) =>
      apiRequest<{ email: string; roleCode: string; expiresAt: string }>(
        `/organizations/${organizationId}/invitations`,
        { method: "POST", body: JSON.stringify(payload) },
      ),
    onSuccess: async (result) => {
      await invalidate();
      setInviteOpen(false);
      setNotice(`Undangan dikirim ke ${result.email} dan berlaku sampai ${formatDate(result.expiresAt)}.`);
      setError(null);
    },
    onError: (cause) => setError(cause instanceof ApiError ? cause.message : "Undangan belum dapat dikirim."),
  });
  const changeRole = useMutation({
    mutationFn: ({ memberId, roleCode }: { memberId: string; roleCode: string }) =>
      apiRequest<OrganizationMember>(`/organizations/${organizationId}/members/${memberId}/role`, {
        method: "PATCH",
        body: JSON.stringify({ roleCode }),
      }),
    onSuccess: async () => { await invalidate(); setNotice("Peran anggota diperbarui."); setError(null); },
    onError: (cause) => setError(cause instanceof ApiError ? cause.message : "Peran belum dapat diperbarui."),
  });
  const deactivate = useMutation({
    mutationFn: (memberId: string) =>
      apiRequest<void>(`/organizations/${organizationId}/members/${memberId}/deactivate`, { method: "POST" }),
    onSuccess: async () => { await invalidate(); setNotice("Keanggotaan dinonaktifkan."); setError(null); },
    onError: (cause) => setError(cause instanceof ApiError ? cause.message : "Keanggotaan belum dapat dinonaktifkan."),
  });

  function submitInvite(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const data = new FormData(event.currentTarget);
    invite.mutate({ email: String(data.get("email")).trim(), roleCode: String(data.get("roleCode")) });
  }

  return (
    <>
      <PageHeading eyebrow="Organisasi" title="Kelola tim" description="Undang anggota dan atur peran tenant sesuai tanggung jawab." action={<button className="inline-flex h-10 items-center gap-2 rounded-xl bg-indigo-600 px-4 text-xs font-semibold text-white hover:bg-indigo-700" onClick={() => { setInviteOpen(true); setError(null); }} type="button"><MailPlus size={16} /> Undang anggota</button>} />
      {(notice || error) && <div className={`mb-5 flex items-center justify-between rounded-xl px-4 py-3 text-sm ${error ? "border border-rose-200 bg-rose-50 text-rose-800" : "border border-emerald-200 bg-emerald-50 text-emerald-800"}`} role={error ? "alert" : "status"}><span>{error ?? notice}</span><button aria-label="Tutup notifikasi" onClick={() => { setError(null); setNotice(null); }} type="button"><X size={15} /></button></div>}

      <section className="rounded-2xl border border-slate-200/80 bg-white p-4 shadow-[0_1px_2px_rgba(15,23,42,0.03)] sm:p-5">
        <div className="flex items-center justify-between border-b border-slate-100 pb-4">
          <div className="flex items-center gap-3"><span className="grid size-10 place-items-center rounded-xl bg-indigo-50 text-indigo-600"><Shield size={18} /></span><div><h2 className="text-sm font-bold text-slate-900">Anggota aktif</h2><p className="mt-1 text-xs text-slate-400">Peran dan akses dalam organisasi ini</p></div></div>
          <span className="text-xs font-semibold text-slate-500">{formatNumber(members.data?.totalItems ?? 0)} anggota</span>
        </div>
        {members.isLoading && <LoadingState label="Memuat anggota..." />}
        {members.isError && <ErrorState message={members.error.message} retry={() => void members.refetch()} />}
        {!members.isLoading && !members.isError && members.data?.items.length === 0 && <div className="py-12 text-center text-sm text-slate-500">Belum ada anggota organisasi.</div>}
        {(members.data?.items.length ?? 0) > 0 && <div className="mt-2 overflow-x-auto"><table className="w-full min-w-[720px] text-left"><thead><tr className="border-b border-slate-100 text-[10px] font-bold uppercase tracking-wider text-slate-400"><th className="py-3 pr-4">Anggota</th><th className="py-3 pr-4">Peran</th><th className="py-3 pr-4">User ID</th><th className="py-3 text-right">Pengaturan akses</th></tr></thead><tbody>
          {members.data?.items.map((member) => <tr className="border-b border-slate-50 last:border-0" key={member.id}>
            <td className="py-3.5 pr-4"><div className="flex items-center gap-3"><span className="grid size-9 place-items-center rounded-full bg-slate-100 text-slate-500"><UserRound size={16} /></span><span><span className="block text-xs font-bold text-slate-800">{member.fullName}</span><span className="mt-1 block text-[10px] text-slate-400">{member.email}</span></span></div></td>
            <td className="py-3.5 pr-4"><span className="inline-flex rounded-full bg-slate-100 px-2.5 py-1 text-[10px] font-bold text-slate-600">{roleLabels[member.roleCode] ?? member.roleCode}</span></td>
            <td className="py-3.5 pr-4 font-mono text-[10px] text-slate-400">{member.userId.slice(0, 8)}…</td>
            <td className="py-3.5 text-right"><div className="inline-flex items-center gap-2">
              <select aria-label={`Ubah peran ${member.fullName}`} className="h-8 max-w-40 rounded-lg border border-slate-200 bg-white px-2 text-[10px] text-slate-600" disabled={changeRole.isPending} onChange={(event) => {
                if (event.target.value !== member.roleCode) changeRole.mutate({ memberId: member.id, roleCode: event.target.value });
              }} value={member.roleCode}>{roles.map((role) => <option key={role} value={role}>{roleLabels[role]}</option>)}</select>
              <button aria-label={`Nonaktifkan ${member.fullName}`} className="rounded-lg p-2 text-slate-400 hover:bg-rose-50 hover:text-rose-600 disabled:opacity-50" disabled={deactivate.isPending} onClick={() => {
                if (window.confirm(`Nonaktifkan akses ${member.fullName}?`)) deactivate.mutate(member.id);
              }} title="Nonaktifkan anggota" type="button"><UserRoundX size={15} /></button>
            </div></td>
          </tr>)}
        </tbody></table></div>}
        <p className="mt-4 border-t border-slate-100 pt-4 text-[10px] leading-5 text-slate-400">Maksimal 100 anggota terbaru ditampilkan. Perubahan akses tetap divalidasi dan dicatat oleh backend.</p>
      </section>

      {inviteOpen && <div className="fixed inset-0 z-50 grid place-items-center bg-slate-950/40 p-4 backdrop-blur-sm"><section aria-modal="true" className="w-full max-w-md rounded-2xl bg-white p-6 shadow-xl" role="dialog"><div className="flex items-start justify-between"><div><p className="text-[10px] font-bold uppercase tracking-[0.15em] text-indigo-600">Organisasi</p><h2 className="mt-1 text-xl font-bold text-slate-950">Undang anggota</h2></div><button aria-label="Tutup" className="rounded-lg p-2 text-slate-400 hover:bg-slate-100" onClick={() => setInviteOpen(false)} type="button"><X size={18} /></button></div><p className="mt-2 text-xs leading-5 text-slate-500">Undangan dikirim melalui email dan berlaku selama tujuh hari.</p><form className="mt-5 space-y-4" onSubmit={submitInvite}><label className="block"><span className="mb-1.5 block text-xs font-semibold text-slate-700">Email anggota</span><input autoComplete="email" className="h-10 w-full rounded-lg border border-slate-200 px-3 text-xs" name="email" required type="email" /></label><label className="block"><span className="mb-1.5 block text-xs font-semibold text-slate-700">Peran</span><select className="h-10 w-full rounded-lg border border-slate-200 px-3 text-xs" name="roleCode" defaultValue="TECHNICIAN">{roles.map((role) => <option key={role} value={role}>{roleLabels[role]}</option>)}</select></label>{invite.isError && <p className="text-xs text-rose-600">{invite.error.message}</p>}<div className="flex justify-end gap-2 pt-2"><button className="h-9 rounded-lg border border-slate-200 px-4 text-xs font-semibold text-slate-600" onClick={() => setInviteOpen(false)} type="button">Batal</button><button className="h-9 rounded-lg bg-indigo-600 px-4 text-xs font-semibold text-white disabled:opacity-60" disabled={invite.isPending} type="submit">{invite.isPending ? "Mengirim..." : "Kirim undangan"}</button></div></form></section></div>}
    </>
  );
}
