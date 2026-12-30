"use client";

import { useState } from "react";
import { toApiError } from "../lib/api";
import { day, STATUS_STYLES, time } from "../lib/format";
import { stopTracking, trackFlight, useTracking } from "../lib/tracking";
import type { FlightStatusInfo } from "../lib/types";

// Shows the new time, with the old one crossed out when it changed.
function When({ label, planned, expected }: { label: string; planned: string; expected: string }) {
  const changed = time(planned) !== time(expected);
  return (
    <div>
      <dt className="text-sm text-muted">{label}</dt>
      <dd className="text-xl font-bold tabular-nums">
        {time(expected)}
        {changed && (
          <span className="ml-2 text-base font-normal text-muted">
            <span className="sr-only">instead of </span>
            <s>{time(planned)}</s>
          </span>
        )}
      </dd>
    </div>
  );
}

export function StatusBadge({ flight }: { flight: FlightStatusInfo }) {
  return (
    <span className={`rounded-full px-3 py-1 text-sm font-semibold ${STATUS_STYLES[flight.status]}`}>{flight.title}</span>
  );
}

export default function FlightStatusCard({ flight }: { flight: FlightStatusInfo }) {
  return (
    <div className="card p-5">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h3 className="font-bold">
          {flight.flightNumber} <span className="font-normal text-muted">{flight.airline}</span>
        </h3>
        <StatusBadge flight={flight} />
      </div>
      <p className="mt-1">
        {flight.fromCity || flight.fromCode} to {flight.toCity || flight.toCode}, {day(flight.departureTime)}
      </p>
      {flight.reason && <p className="mt-1 font-semibold">Reason: {flight.reason}</p>}
      {flight.status !== "CANCELLED" && (
        <dl className="mt-3 flex flex-wrap gap-x-10 gap-y-2">
          <When label={["DEPARTED", "LANDED"].includes(flight.status) ? "Left" : "Leaves"} planned={flight.departureTime} expected={flight.expectedDeparture} />
          <When label={flight.status === "LANDED" ? "Landed" : "Expected arrival"} planned={flight.arrivalTime} expected={flight.expectedArrival} />
        </dl>
      )}
      {flight.updates.length > 0 ? (
        <details className="mt-3">
          <summary className="link cursor-pointer py-1">All updates ({flight.updates.length})</summary>
          <ol className="mt-2 grid gap-3 border-l-2 border-line pl-4">
            {flight.updates.map((update) => (
              <li key={update.at + update.title}>
                <p className="font-semibold">{update.title}</p>
                <p className="text-sm text-muted">
                  {day(update.at)}, {time(update.at)}
                  {update.reason && `. ${update.reason}`}
                </p>
              </li>
            ))}
          </ol>
        </details>
      ) : (
        <p className="mt-3 text-sm text-muted">Live updates start 24 hours before the flight leaves.</p>
      )}
      <div className="mt-3">
        <TrackButton flightId={flight.flightId} name={flight.flightNumber} />
      </div>
    </div>
  );
}

export function TrackButton({ flightId, name }: { flightId: string; name: string }) {
  const { flights } = useTracking();
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const tracked = flights.some(({ flight }) => flight.flightId === flightId);

  async function change() {
    setBusy(true);
    setError("");
    try {
      await (tracked ? stopTracking(flightId) : trackFlight(flightId));
    } catch (e) {
      const problem = toApiError(e);
      setError(problem.status === 401 ? "Log in to track flights." : problem.message);
    }
    setBusy(false);
  }

  return (
    <>
      <button type="button" className="btn btn-plain" onClick={change} disabled={busy} aria-label={`${tracked ? "Stop tracking" : "Track"} ${name}`}>
        {tracked ? "Stop tracking" : "Track this flight"}
      </button>
      {error && <p role="alert" className="mt-1 text-sm font-semibold text-danger">{error}</p>}
    </>
  );
}
