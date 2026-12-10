"use client";

import { useState } from "react";
import { t } from "@/i18n";
import { PageTitle } from "@/components/common/PageTitle";
import { Tabs, TabsContent, TabsList, TabsTrigger } from "@/components/ui/tabs";
import { ArrivalsTable } from "@/features/communication/omnichannel/components/live/ArrivalsTable";
import { LiveBoard } from "@/features/communication/omnichannel/components/live/LiveBoard";
import { LiveSummary } from "@/features/communication/omnichannel/components/live/LiveSummary";
import {
  useMonitorArrivals,
  useMonitorBoard,
  useMonitorSummary,
} from "@/features/communication/omnichannel/hooks/useMonitor";
import {
  useConversationAction,
  useNow,
  useOmnichannelPermissions,
} from "@/features/communication/omnichannel/hooks/useOmnichannel";

export default function LivePage() {
  const { canMonitor, canTakeover, canUpdate } = useOmnichannelPermissions();
  const [tab, setTab] = useState("board");
  const now = useNow();
  const summary = useMonitorSummary(canMonitor);
  const board = useMonitorBoard(canMonitor && tab === "board");
  const arrivals = useMonitorArrivals(canMonitor && tab === "arrivals");
  const action = useConversationAction();

  if (!canMonitor) {
    return <p className="py-10 text-center text-sm text-muted-foreground">{t("live.denied")}</p>;
  }
  const failed = summary.isError || board.isError || arrivals.isError;

  return (
    <div className="space-y-4">
      <PageTitle>{t("live.title")}</PageTitle>
      {failed && (
        <p role="alert" className="text-sm text-destructive">
          {t("live.error")}
        </p>
      )}
      {summary.data && <LiveSummary summary={summary.data} now={now} />}
      <Tabs value={tab} onValueChange={setTab}>
        <TabsList>
          <TabsTrigger value="board">{t("live.tab.board")}</TabsTrigger>
          <TabsTrigger value="arrivals">{t("live.tab.arrivals")}</TabsTrigger>
        </TabsList>
        <TabsContent value="board">
          {board.data && (
            <LiveBoard
              board={board.data}
              now={now}
              canAssign={(canTakeover || canUpdate) && !action.isPending}
              onAssign={(conversationId, userId) =>
                action.mutate({ conversationId, action: { type: "assign", userId } })
              }
            />
          )}
        </TabsContent>
        <TabsContent value="arrivals">
          {arrivals.data && <ArrivalsTable arrivals={arrivals.data} />}
        </TabsContent>
      </Tabs>
    </div>
  );
}
