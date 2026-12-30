"use client";

import Link from "next/link";
import { useState } from "react";
import { Field } from "../components/Field";
import { ErrorBox, FormError, Loading } from "../components/Messages";
import { api, ApiError, toApiError } from "../lib/api";
import { useApi } from "../lib/hooks";
import { updateSessionUser } from "../lib/session";
import type { User } from "../lib/types";
import TravelChoices from "./TravelChoices";

export default function Profile() {
  const { data: user, error, reload, setData } = useApi<User>("/user/me");
  const [editing, setEditing] = useState(false);
  const [saved, setSaved] = useState(false);
  if (error) return <div className="page"><ErrorBox error={error} onRetry={reload} /></div>;
  if (!user) return <div className="page"><Loading text="Loading your profile…" /></div>;

  function done(updated: User) {
    setData(updated);
    updateSessionUser(updated);
    setEditing(false);
    setSaved(true);
  }

  const rows = [
    ["Name", [user.firstname, user.lastname].filter(Boolean).join(" ")],
    ["Email", user.email],
    ["Phone", user.phoneNumber || "Not added"],
    ["Account type", user.role === "ADMIN" ? "Admin" : "Traveller"],
  ];
  return (
    <div className="page max-w-2xl">
      <h1 className="text-3xl font-bold">Your profile</h1>
      {editing ? (
        <EditProfile user={user} onDone={done} onCancel={() => setEditing(false)} />
      ) : (
        <>
          <dl className="card mt-5 divide-y divide-line px-5">
            {rows.map(([name, value]) => (
              <div key={name} className="grid gap-1 py-4 sm:grid-cols-[10rem_1fr]">
                <dt className="text-muted">{name}</dt>
                <dd className="font-semibold wrap-anywhere">{value}</dd>
              </div>
            ))}
          </dl>
          <p role="status" className="mt-3 font-semibold text-good">{saved && "Your profile is saved."}</p>
          <div className="mt-3 flex flex-wrap gap-3">
            <button type="button" className="btn" onClick={() => { setSaved(false); setEditing(true); }}>
              Edit profile
            </button>
            <Link href="/trips" className="btn btn-plain">
              My trips
            </Link>
          </div>
          <TravelChoices />
        </>
      )}
    </div>
  );
}

function EditProfile({ user, onDone, onCancel }: { user: User; onDone: (user: User) => void; onCancel: () => void }) {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<ApiError | null>(null);

  async function submit(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = Object.fromEntries(new FormData(event.currentTarget));
    setBusy(true);
    setError(null);
    try {
      onDone(await api<User>("/user/me", "PUT", form));
    } catch (e) {
      setError(toApiError(e));
      setBusy(false);
    }
  }

  return (
    <form onSubmit={submit} noValidate className="card mt-5 grid gap-4 p-5 sm:grid-cols-2">
      <Field label="First name" name="firstname" autoComplete="given-name" maxLength={50} defaultValue={user.firstname} error={error} />
      <Field label="Last name (optional)" name="lastname" autoComplete="family-name" maxLength={50} defaultValue={user.lastname ?? ""} error={error} />
      <Field label="Phone (optional)" name="phoneNumber" type="tel" autoComplete="tel" maxLength={20} defaultValue={user.phoneNumber ?? ""} error={error} />
      <Field label="Email" value={user.email} hint="You log in with this, so it cannot be changed here." disabled />
      <div className="grid gap-4 sm:col-span-2">
        <FormError error={error} />
        <div className="flex flex-wrap gap-3">
          <button className="btn" disabled={busy}>{busy ? "Saving…" : "Save changes"}</button>
          <button type="button" className="btn btn-plain" onClick={onCancel} disabled={busy}>Cancel</button>
        </div>
      </div>
    </form>
  );
}
