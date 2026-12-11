"use client";

import { useAuth } from "@/components/auth-provider";
import { apiRequest } from "@/lib/api";
import type { Organization } from "@/lib/types";
import { useQuery } from "@tanstack/react-query";
import { useRouter } from "next/navigation";
import { useEffect } from "react";

export default function Home() {
  const { status, error, retryRestore } = useAuth();
  const router = useRouter();
  const organizations = useQuery({
    queryKey: ["organizations"],
    queryFn: () => apiRequest<Organization[]>("/me/organizations"),
    enabled: status === "authenticated",
  });

  useEffect(() => {
    if (status === "anonymous") router.replace("/login");
    if (status === "authenticated" && organizations.data?.[0]) {
      router.replace(`/organizations/${organizations.data[0].id}/dashboard`);
    }
  }, [organizations.data, router, status]);

  if (status === "error") {
    return (
      <main className="grid min-h-screen place-items-center bg-[#f6f7fb]">
        <div className="text-center">
          <p className="text-sm text-slate-600">{error}</p>
          <button className="mt-4 rounded-lg bg-slate-900 px-4 py-2 text-sm text-white" onClick={() => void retryRestore()}>
            Coba lagi
          </button>
        </div>
      </main>
    );
  }

  return (
    <main className="grid min-h-screen place-items-center bg-[#f6f7fb]">
      <div className="size-9 animate-pulse rounded-xl bg-indigo-200" aria-label="Memuat workspace" />
    </main>
  );
}
