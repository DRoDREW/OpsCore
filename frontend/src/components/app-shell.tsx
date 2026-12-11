"use client";

import { useAuth } from "@/components/auth-provider";
import { apiRequest } from "@/lib/api";
import type { Organization } from "@/lib/types";
import { useQuery } from "@tanstack/react-query";
import {
  ArrowUpRight,
  Boxes,
  ClipboardCheck,
  FileBarChart,
  LayoutDashboard,
  LogOut,
  Menu,
  Users,
  Wrench,
} from "lucide-react";
import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import { useEffect, useState } from "react";
import type { ReactNode } from "react";

const navigation = [
  { label: "Ringkasan", segment: "dashboard", icon: LayoutDashboard },
  { label: "Aset", segment: "assets", icon: Boxes },
  { label: "Maintenance", segment: "maintenance-requests", icon: Wrench },
  { label: "Work orders", segment: "work-orders", icon: ClipboardCheck },
  { label: "Tim", segment: "team", icon: Users },
  { label: "Laporan", segment: "reports", icon: FileBarChart },
];

export function AppShell({ children }: Readonly<{ children: ReactNode }>) {
  const { user, status, error, retryRestore, signOut } = useAuth();
  const router = useRouter();
  const pathname = usePathname();
  const [menuOpen, setMenuOpen] = useState(false);
  const organizationId = pathname.split("/")[2] ?? "";
  const organizationsQuery = useQuery({
    queryKey: ["organizations"],
    queryFn: () => apiRequest<Organization[]>("/me/organizations"),
    enabled: status === "authenticated",
  });

  useEffect(() => {
    if (status === "anonymous") router.replace("/login");
  }, [router, status]);

  useEffect(() => {
    if (!organizationsQuery.data?.length) return;
    if (!organizationsQuery.data.some((organization) => organization.id === organizationId)) {
      router.replace(`/organizations/${organizationsQuery.data[0].id}/dashboard`);
    }
  }, [organizationId, organizationsQuery.data, router]);

  if (status === "checking") return <FullScreenMessage title="Memeriksa sesi..." />;
  if (status === "error") {
    return <FullScreenMessage title={error ?? "Sesi tidak tersedia"} action={retryRestore} actionLabel="Coba lagi" />;
  }
  if (status === "anonymous") return <FullScreenMessage title="Mengarahkan ke halaman masuk..." />;
  if (organizationsQuery.isLoading) return <FullScreenMessage title="Memuat organisasi..." />;
  if (organizationsQuery.isError) {
    return (
      <FullScreenMessage
        title="Organisasi tidak dapat dimuat"
        action={() => void organizationsQuery.refetch()}
        actionLabel="Coba lagi"
      />
    );
  }

  const organizations = organizationsQuery.data ?? [];
  const organization = organizations.find((candidate) => candidate.id === organizationId);

  if (organizations.length === 0) {
    return (
      <main className="grid min-h-screen place-items-center bg-[#f6f7fb] px-5">
        <section className="max-w-lg rounded-3xl border border-slate-200 bg-white p-8 text-center shadow-sm">
          <div className="mx-auto grid size-14 place-items-center rounded-2xl bg-indigo-50 text-indigo-700">
            <Boxes size={25} />
          </div>
          <h1 className="mt-5 text-2xl font-semibold text-slate-950">Belum ada organisasi</h1>
          <p className="mt-2 text-sm leading-6 text-slate-600">
            Minta administrator mengirim undangan ke alamat {user?.email}.
          </p>
          <button
            className="mt-6 rounded-xl bg-slate-950 px-4 py-2.5 text-sm font-medium text-white hover:bg-slate-800"
            onClick={() => void signOut().catch(() => undefined)}
            type="button"
          >
            Keluar
          </button>
        </section>
      </main>
    );
  }

  if (!organization) return <FullScreenMessage title="Membuka ruang kerja..." />;

  const orgBase = `/organizations/${organization.id}`;
  const initials = user?.email.slice(0, 2).toUpperCase() ?? "OP";

  return (
    <div className="min-h-screen bg-[#f6f7fb] text-slate-900">
      <aside className="fixed inset-y-0 left-0 z-30 hidden w-[252px] flex-col border-r border-slate-200 bg-white px-4 py-5 lg:flex">
        <Link className="flex items-center gap-3 px-2" href={`${orgBase}/dashboard`}>
          <div className="grid size-10 place-items-center rounded-xl bg-indigo-600 text-white shadow-sm shadow-indigo-200">
            <Boxes size={21} strokeWidth={2.2} />
          </div>
          <div>
            <div className="text-[15px] font-bold tracking-tight text-slate-950">OpsCore</div>
            <div className="text-[10px] font-semibold uppercase tracking-[0.16em] text-slate-600">
              Operations suite
            </div>
          </div>
        </Link>

        <div className="mt-8 px-2">
          <label className="mb-2 block text-[10px] font-bold uppercase tracking-[0.14em] text-slate-600">
            Organisasi aktif
          </label>
          <select
            aria-label="Pilih organisasi"
            className="w-full rounded-xl border border-slate-200 bg-slate-50 px-3 py-2.5 text-sm font-semibold text-slate-700 outline-none focus:border-indigo-400 focus:ring-4 focus:ring-indigo-100"
            onChange={(event) => router.push(`/organizations/${event.target.value}/dashboard`)}
            value={organization.id}
          >
            {organizations.map((item) => (
              <option key={item.id} value={item.id}>
                {item.name}
              </option>
            ))}
          </select>
        </div>

        <div className="mt-8 px-3 text-[10px] font-bold uppercase tracking-[0.16em] text-slate-600">
          Workspace
        </div>
        <nav className="mt-3 flex flex-1 flex-col gap-1">
          {navigation.map(({ label, segment, icon: Icon }) => {
            const href = `${orgBase}/${segment}`;
            const active = pathname === href || pathname.startsWith(`${href}/`);
            return (
              <Link
                aria-current={active ? "page" : undefined}
                className={`group flex items-center gap-3 rounded-xl px-3 py-2.5 text-[13px] font-medium transition ${
                  active
                    ? "bg-indigo-50 text-indigo-700"
                    : "text-slate-600 hover:bg-slate-50 hover:text-slate-900"
                }`}
                href={href}
                key={segment}
              >
                <Icon className={active ? "text-indigo-600" : "text-slate-400 group-hover:text-slate-600"} size={17} />
                <span>{label}</span>
                {active && <span className="ml-auto size-1.5 rounded-full bg-indigo-600" />}
              </Link>
            );
          })}
        </nav>

        <div className="rounded-2xl bg-slate-50 p-3.5">
          <div className="flex items-center gap-3">
            <div className="grid size-9 shrink-0 place-items-center rounded-full bg-indigo-100 text-xs font-bold text-indigo-700">
              {initials}
            </div>
            <div className="min-w-0 flex-1">
              <p className="truncate text-xs font-semibold text-slate-800">{user?.email}</p>
              <p className="mt-0.5 text-[10px] text-slate-600">Akun aktif</p>
            </div>
            <button
              aria-label="Keluar"
              className="rounded-lg p-2 text-slate-600 hover:bg-white hover:text-slate-700"
              onClick={() => void signOut().catch(() => undefined)}
              type="button"
            >
              <LogOut size={15} />
            </button>
          </div>
        </div>
      </aside>

      <div className="lg:pl-[252px]">
        <header className="sticky top-0 z-20 border-b border-slate-200/80 bg-white/90 backdrop-blur-xl">
          <div className="flex h-[68px] items-center justify-between px-4 sm:px-7 lg:px-9">
            <div className="flex min-w-0 items-center gap-3">
              <button
                aria-label="Buka navigasi"
                className="rounded-lg p-2 text-slate-500 hover:bg-slate-100 lg:hidden"
                onClick={() => setMenuOpen((open) => !open)}
                type="button"
              >
                <Menu size={19} />
              </button>
              <div className="min-w-0">
                <p className="truncate text-xs font-semibold text-slate-600">{organization.name}</p>
                <p className="text-sm font-bold tracking-tight text-slate-900">Operations workspace</p>
              </div>
            </div>
            <div className="flex items-center gap-3">
              <span className="hidden max-w-48 truncate text-xs text-slate-600 sm:block">{user?.email}</span>
              <div className="grid size-9 place-items-center rounded-full bg-slate-900 text-xs font-bold text-white">
                {initials}
              </div>
            </div>
          </div>
          {menuOpen && (
            <nav className="grid grid-cols-2 gap-1 border-t border-slate-100 p-3 sm:grid-cols-3 lg:hidden">
              {navigation.map(({ label, segment, icon: Icon }) => (
                <Link
                  className="flex items-center gap-2 rounded-lg px-3 py-2.5 text-xs font-medium text-slate-600 hover:bg-slate-100"
                  href={`${orgBase}/${segment}`}
                  key={segment}
                  onClick={() => setMenuOpen(false)}
                >
                  <Icon size={15} />
                  {label}
                </Link>
              ))}
            </nav>
          )}
        </header>
        <main className="mx-auto max-w-[1440px] px-4 py-7 sm:px-7 sm:py-9 lg:px-9">{children}</main>
        <footer className="px-4 pb-6 text-center text-[11px] text-slate-600 sm:px-7 lg:px-9">
          OpsCore · data akses mengikuti organisasi dan role pengguna
          <ArrowUpRight className="ml-1 inline-block" size={11} />
        </footer>
      </div>
    </div>
  );
}

function FullScreenMessage({
  title,
  action,
  actionLabel,
}: {
  title: string;
  action?: () => void;
  actionLabel?: string;
}) {
  return (
    <main className="grid min-h-screen place-items-center bg-[#f6f7fb] px-5">
      <section className="text-center">
        <div className="mx-auto mb-4 size-9 animate-pulse rounded-xl bg-indigo-200" />
        <p className="text-sm font-medium text-slate-600">{title}</p>
        {action && (
          <button
            className="mt-4 rounded-lg bg-slate-900 px-4 py-2 text-sm font-medium text-white"
            onClick={action}
            type="button"
          >
            {actionLabel ?? "Coba lagi"}
          </button>
        )}
      </section>
    </main>
  );
}
