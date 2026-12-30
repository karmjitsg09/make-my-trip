"use client";

import { useState } from "react";
import { toApiError } from "../lib/api";

// A small button that saves a seat or a room for the next booking.
export default function SaveChoice({ label, saved, onSave }: { label: string; saved: boolean; onSave: () => Promise<void> }) {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  if (saved) return <p role="status" className="text-sm font-semibold text-good">✓ This is saved as your usual choice.</p>;

  async function save() {
    setBusy(true);
    setError("");
    try {
      await onSave();
    } catch (e) {
      setError(toApiError(e).message);
    }
    setBusy(false);
  }

  return (
    <div>
      <button type="button" className="btn btn-plain" onClick={save} disabled={busy}>
        {label}
      </button>
      {error && <p role="alert" className="mt-1 text-sm font-semibold text-danger">{error}</p>}
    </div>
  );
}
