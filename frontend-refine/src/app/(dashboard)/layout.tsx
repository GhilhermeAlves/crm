"use client";

import { ProtectedRoute } from "@/components/layout/ProtectedRoute";
import { PresenceSignal } from "@/features/communication/omnichannel/components/PresenceSignal";
import { DashboardLayout } from "@/components/layout/DashboardLayout";

export default function DashboardLayoutWrapper({ children }: { children: React.ReactNode }) {
  return (
    <ProtectedRoute>
      <PresenceSignal />
      <DashboardLayout>{children}</DashboardLayout>
    </ProtectedRoute>
  );
}
