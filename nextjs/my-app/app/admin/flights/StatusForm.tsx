"use client";

import { useState } from "react";
import { Field, SelectField } from "../../components/Field";
import FlightStatusCard from "../../components/FlightStatusCard";
import { FormError } from "../../components/Messages";
import { api, ApiError, toApiError } from "../../lib/api";
import { useApi } from "../../lib/hooks";
import type { FlightStatusInfo } from "../../lib/types";

const STATUSES = { SCHEDULED: "On time", DELAYED: "Delayed", BOARDING: "Boarding", DEPARTED: "Departed", LANDED: "Landed", CANCELLED: "Cancelled" };

// Sends news to everyone who tracks this flight.
export default function StatusForm({ flightId }: { flightId: string }) {
  const { data, setData } = useApi<FlightStatusInfo>(`/flights/${encodeURIComponent(flightId)}/status`);
  const [status, setStatus] = useState("DELAYED");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<ApiError | null>(null);
  const [message, setMessage] = useState("");

  async function submit(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    setBusy(true);
    setError(null);
    setMessage("");
    try {
      const body = { status, delayMinutes: Number(form.get("delayMinutes")) || 0, reason: form.get("reason") };
      setData(await api<FlightStatusInfo>(`/admin/flights/${encodeURIComponent(flightId)}/status`, "POST", body));
      setMessage("Sent. Travellers who track this flight will see it.");
    } catch (e) {
      setError(toApiError(e));
    }
    setBusy(false);
  }

  return (
    <section className="mt-10">
      <h2 className="text-2xl font-bold">Live status</h2>
      <form onSubmit={submit} noValidate className="card mt-4 grid items-start gap-4 p-5 sm:grid-cols-2">
        <SelectField label="New status" name="status" value={status} onChange={(e) => setStatus(e.target.value)} error={error}>
          {Object.entries(STATUSES).map(([value, name]) => <option key={value} value={value}>{name}</option>)}
        </SelectField>
        <Field label="Delay in minutes" name="delayMinutes" type="number" min={0} max={1440} defaultValue={0} hint="0 when the flight is on time" error={error} />
        <Field className="sm:col-span-2" label="Reason (optional)" name="reason" maxLength={200} placeholder="Fog at the airport" error={error} />
        <div className="grid gap-3 sm:col-span-2">
          <FormError error={error} />
          <button className="btn justify-self-start" disabled={busy}>{busy ? "Sending…" : "Send update"}</button>
          <p role="status" className="font-semibold text-good">{message}</p>
        </div>
      </form>
      {data && <div className="mt-4"><FlightStatusCard flight={data} /></div>}
    </section>
  );
}
