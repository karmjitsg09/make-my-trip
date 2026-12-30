"use client";

import Link from "next/link";
import { useEffect, useState, useSyncExternalStore } from "react";
import { Field } from "../components/Field";
import FlightStatusCard, { StatusBadge, TrackButton } from "../components/FlightStatusCard";
import { Empty, ErrorBox, Loading } from "../components/Messages";
import { toApiError } from "../lib/api";
import { day, time } from "../lib/format";
import { useApi } from "../lib/hooks";
import { useSession } from "../lib/session";
import { markSeen, startDemoFlight, useTracking } from "../lib/tracking";
import type { FlightStatusInfo } from "../lib/types";

const FIRST_ROWS = 12;

export default function FlightStatusPage() {
  const { ready, session } = useSession();
  return (
    <div className="page">
      <h1 className="text-3xl font-bold">Flight status</h1>
      <p className="mt-1 max-w-prose text-muted">
        Track flights to hear about delays, boarding and new arrival times. The news comes from our own practice feed, not
        from a real airline.
      </p>
      {ready && session && <MyFlights />}
      {ready && !session && (
        <p className="card mt-5 p-5">
          <Link href="/login?next=/status" className="link">Log in</Link> to track flights and get notifications.
        </p>
      )}
      <Board />
    </div>
  );
}

function MyFlights() {
  const { flights } = useTracking();
  const [error, setError] = useState("");
  const unseen = flights.reduce((sum, tracked) => sum + tracked.unseen, 0);

  // Being on this page counts as having read the news.
  useEffect(() => {
    if (unseen > 0) markSeen().catch(() => {});
  }, [unseen]);

  function demo() {
    setError("");
    startDemoFlight().catch((e) => setError(toApiError(e).message));
  }

  return (
    <section className="mt-6">
      <div className="flex flex-wrap items-center gap-3">
        <h2 className="mr-auto text-2xl font-bold">My tracked flights</h2>
        <NotificationButton />
        <button type="button" className="btn btn-plain" onClick={demo}>
          Play a demo flight
        </button>
      </div>
      <p className="mt-1 text-sm text-muted">The demo flight goes from delay to landing in about two minutes.</p>
      {error && <p role="alert" className="mt-2 font-semibold text-danger">{error}</p>}
      {flights.length === 0 ? (
        <div className="mt-4">
          <Empty title="You are not tracking any flights">
            Flights you pay for are added by themselves. You can also track any flight below.
          </Empty>
        </div>
      ) : (
        <ul className="mt-4 grid items-start gap-4 md:grid-cols-2">
          {flights.map(({ flight }) => (
            <li key={flight.flightId}>
              <FlightStatusCard flight={flight} />
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}

const noUpdates = () => () => {};

function NotificationButton() {
  const saved = useSyncExternalStore(noUpdates, () => ("Notification" in window ? Notification.permission : "missing"), () => "missing");
  const [asked, setAsked] = useState("");
  const permission = asked || saved;
  if (permission === "missing") return null;
  if (permission === "granted") return <p className="font-semibold text-good">Notifications are on</p>;
  if (permission === "denied") {
    return <p className="text-sm text-muted">Notifications are blocked. You can allow them in your browser’s site settings.</p>;
  }
  return (
    <button type="button" className="btn" onClick={async () => setAsked(await Notification.requestPermission())}>
      Turn on notifications
    </button>
  );
}

function Board() {
  const [typed, setTyped] = useState("");
  const [number, setNumber] = useState("");
  const [all, setAll] = useState(false);
  const { data, error, reload } = useApi<FlightStatusInfo[]>(`/flights/live?${new URLSearchParams({ number })}`, 30000);
  const shown = all ? data : data?.slice(0, FIRST_ROWS);

  return (
    <section className="mt-10">
      <h2 className="text-2xl font-bold">Flights today</h2>
      <form
        className="mt-3 flex max-w-md items-end gap-3"
        onSubmit={(event) => {
          event.preventDefault();
          setNumber(typed.trim());
        }}
      >
        <Field className="flex-1" label="Flight number" placeholder="NLG101" maxLength={10} value={typed} onChange={(e) => setTyped(e.target.value)} />
        <button className="btn">Find</button>
      </form>
      <div className="mt-4">
        {error && <ErrorBox error={error} onRetry={reload} />}
        {!error && !data && <Loading text="Loading flights…" />}
        {data && data.length === 0 && (
          <Empty title="No flights found">This list has flights that left in the last 6 hours or leave in the next 24 hours.</Empty>
        )}
        <ul className="grid gap-3">
          {shown?.map((flight) => (
            <li key={flight.flightId} className="card grid items-center gap-3 p-4 sm:grid-cols-[7rem_1fr_auto_auto]">
              <strong>{flight.flightNumber}</strong>
              <div>
                <p>
                  {flight.fromCity} to {flight.toCity}
                </p>
                <p className="text-sm text-muted">
                  {day(flight.departureTime)}, {time(flight.expectedDeparture)} to {time(flight.expectedArrival)}
                  {flight.reason && `. ${flight.reason}`}
                </p>
              </div>
              <div className="justify-self-start">
                <StatusBadge flight={flight} />
              </div>
              <TrackButton flightId={flight.flightId} name={flight.flightNumber} />
            </li>
          ))}
        </ul>
        {!all && data && data.length > FIRST_ROWS && (
          <button type="button" className="btn btn-plain mt-4" onClick={() => setAll(true)}>
            Show all {data.length} flights
          </button>
        )}
      </div>
    </section>
  );
}
