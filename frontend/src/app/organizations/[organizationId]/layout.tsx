import { AppShell } from "@/components/app-shell";
import type { ReactNode } from "react";
import { Suspense } from "react";

export default function OrganizationLayout({ children }: Readonly<{ children: ReactNode }>) {
  return (
    <Suspense fallback={<main className="grid min-h-screen place-items-center bg-[#f6f7fb] text-sm text-slate-500">Memuat workspace...</main>}>
      <AppShell>{children}</AppShell>
    </Suspense>
  );
}
