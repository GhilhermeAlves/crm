"use client";

import { ProtectedRoute } from "@/components/layout/ProtectedRoute";
import { PresenceSignal } from "@/features/communication/omnichannel/components/PresenceSignal";
import { DashboardLayout } from "@/components/layout/DashboardLayout";
import { WelcomeTour } from "@/features/onboarding-tour/components/WelcomeTour";

export default function DashboardLayoutWrapper({ children }: { children: React.ReactNode }) {
  return (
    <ProtectedRoute>
      <PresenceSignal />
      <DashboardLayout>{children}</DashboardLayout>
      <WelcomeTour />
    </ProtectedRoute>
  );
}
