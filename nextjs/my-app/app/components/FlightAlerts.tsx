"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { useEffect } from "react";
import { turnOnPush } from "../lib/push";
import { refreshSaved, useSaved } from "../lib/saved";
import { useSession } from "../lib/session";
import { closeAlert, refreshTracking, useTracking } from "../lib/tracking";

// On every page: asks for news about tracked flights and saved prices, and shows it in the corner.
export default function FlightAlerts() {
  const { session } = useSession();
  const { flights, alerts } = useTracking();
  const pathname = usePathname(); // a new page may follow a new booking, so we ask again
  const userId = session?.user.id;
  const tracking = flights.length > 0;
  const demoRunning = flights.some(({ flight }) => flight.demo && flight.status !== "LANDED");

  useEffect(() => {
    refreshTracking().catch(() => {});
    if (!userId || !tracking) return;
    const timer = setInterval(() => refreshTracking().catch(() => {}), demoRunning ? 4000 : 30000);
    return () => clearInterval(timer);
  }, [userId, tracking, demoRunning, pathname]);

  // Does nothing until the user has pressed "Turn on notifications" once.
  useEffect(() => {
    if (userId) turnOnPush();
  }, [userId]);

  const saving = useSaved().length > 0;
  useEffect(() => {
    refreshSaved().catch(() => {});
    if (!userId || !saving) return;
    const timer = setInterval(() => !document.hidden && refreshSaved().catch(() => {}), 60000);
    return () => clearInterval(timer);
  }, [userId, saving]);

  return (
    <div role="status" aria-label="News" className="fixed inset-x-4 bottom-4 z-40 grid gap-2 sm:left-auto sm:w-96">
      {alerts.map((alert) => (
        <div key={alert.id} className="flex items-start gap-3 rounded-xl border border-marigold bg-white p-4 shadow-lg">
          <div className="min-w-0 flex-1">
            <p className="font-bold">{alert.title}</p>
            <p className="text-sm text-muted">{alert.text}</p>
            <Link href={alert.href} onClick={() => closeAlert(alert.id)} className="link text-sm">
              {alert.link}
            </Link>
          </div>
          <button type="button" onClick={() => closeAlert(alert.id)} className="size-11 shrink-0 rounded-lg text-xl hover:bg-mist" aria-label={`Close: ${alert.title}`}>
            ×
          </button>
        </div>
      ))}
    </div>
  );
}
