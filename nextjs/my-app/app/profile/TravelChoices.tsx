"use client";

import { useState } from "react";
import { SelectField } from "../components/Field";
import { FormError } from "../components/Messages";
import { ApiError, toApiError } from "../lib/api";
import { CABIN_NAMES } from "../lib/format";
import { POSITION_NAMES } from "../lib/seats";
import type { CabinType, SeatPosition } from "../lib/types";
import { usePreferences } from "../lib/usePreferences";

const ROOMS = ["Standard", "Deluxe", "Family Suite"];

// The usual seat, cabin and room. They are used the next time the user books.
export default function TravelChoices() {
  const { preferences, loaded, save } = usePreferences();
  const [error, setError] = useState<ApiError | null>(null);
  const [message, setMessage] = useState("");
  if (!loaded) return null;
  const { roomTypeName } = preferences;
  const rooms = roomTypeName && !ROOMS.includes(roomTypeName) ? [...ROOMS, roomTypeName] : ROOMS;

  async function submit(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    setError(null);
    setMessage("");
    try {
      await save({
        seatPosition: (form.get("seatPosition") || null) as SeatPosition | null,
        cabinType: (form.get("cabinType") || null) as CabinType | null,
        roomTypeName: (form.get("roomTypeName") || null) as string | null,
      });
      setMessage("Your usual choices are saved.");
    } catch (e) {
      setError(toApiError(e));
    }
  }

  return (
    <form onSubmit={submit} className="mt-10">
      <h2 className="text-2xl font-bold">Your usual choices</h2>
      <p className="text-muted">We use these to pick a seat for you and to mark your cabin and room.</p>
      <div className="card mt-4 grid gap-4 p-5 sm:grid-cols-3">
        <SelectField label="Seat" name="seatPosition" defaultValue={preferences.seatPosition ?? ""} error={error}>
          <option value="">No preference</option>
          {Object.entries(POSITION_NAMES).map(([value, name]) => <option key={value} value={value}>{name}</option>)}
        </SelectField>
        <SelectField label="Cabin" name="cabinType" defaultValue={preferences.cabinType ?? ""} error={error}>
          <option value="">No preference</option>
          {Object.entries(CABIN_NAMES).map(([value, name]) => <option key={value} value={value}>{name}</option>)}
        </SelectField>
        <SelectField label="Hotel room" name="roomTypeName" defaultValue={roomTypeName ?? ""} error={error}>
          <option value="">No preference</option>
          {rooms.map((name) => <option key={name}>{name}</option>)}
        </SelectField>
      </div>
      <FormError error={error} />
      <div className="mt-4 flex flex-wrap items-center gap-3">
        <button className="btn">Save choices</button>
        <p role="status" className="font-semibold text-good">{message}</p>
      </div>
    </form>
  );
}
