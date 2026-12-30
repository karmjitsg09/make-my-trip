"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { useEffect } from "react";
import { useSession } from "../lib/session";
import { closeAlert, refreshTracking, useTracking } from "../lib/tracking";

// On every page: asks for news about tracked flights and shows it in the corner.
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

  return (
    <div role="status" aria-label="Flight news" className="fixed inset-x-4 bottom-4 z-40 grid gap-2 sm:left-auto sm:w-96">
      {alerts.map((alert) => (
        <div key={alert.id} className="flex items-start gap-3 rounded-xl border border-line border-l-4 border-l-marigold bg-white p-4 shadow-lg">
          <div className="min-w-0 flex-1">
            <p className="font-bold">{alert.title}</p>
            <p className="text-sm text-muted">{alert.text}</p>
            <Link href="/status" onClick={() => closeAlert(alert.id)} className="link text-sm">
              See the flight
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
