"use client";

import Link from "next/link";
import { useState } from "react";
import { api, toApiError } from "../lib/api";
import { day, rupees, time } from "../lib/format";
import { useApi } from "../lib/hooks";
import type { PriceFreeze, PriceLine } from "../lib/types";
import PriceGraph from "./PriceGraph";

type Target = Pick<PriceFreeze, "type" | "targetId" | "option" | "checkIn" | "checkOut">;
type Props = {
  target: Target;
  // What the price is now, and why it is not the standard price
  price: number;
  standardPrice: number;
  adjustments: PriceLine[];
  unit: string;
  historyPath: string;
  historyTitle: string;
};

export default function PriceNotes({ target, price, standardPrice, adjustments, unit, historyPath, historyTitle }: Props) {
  const [open, setOpen] = useState(false);
  return (
    <div className="mt-4 grid gap-4 border-t border-line pt-4">
      {adjustments.length > 0 && (
        <dl className="grid grid-cols-[1fr_auto] gap-x-4 gap-y-1 text-sm tabular-nums">
          <dt>Standard price {unit}</dt>
          <dd className="text-right">{rupees(standardPrice)}</dd>
          {adjustments.map((line) => (
            <div key={line.label} className="contents">
              <dt>{line.label}</dt>
              <dd className="text-right">+{rupees(line.amount)}</dd>
            </div>
          ))}
          <dt className="font-bold">Price now</dt>
          <dd className="text-right font-bold">{rupees(price)}</dd>
        </dl>
      )}
      <Freeze target={target} price={price} unit={unit} />
      <details onToggle={(event) => setOpen(event.currentTarget.open)}>
        <summary className="link cursor-pointer py-1">{historyTitle}</summary>
        {open && <div className="mt-3"><PriceGraph path={historyPath} /></div>}
      </details>
    </div>
  );
}

function Freeze({ target, price, unit }: { target: Target; price: number; unit: string }) {
  const { data: freezes, setData } = useApi<PriceFreeze[]>("/price-freezes");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const mine = freezes?.find((freeze) =>
    (["type", "targetId", "option", "checkIn", "checkOut"] as const).every((name) => freeze[name] === target[name]));

  async function run(work: () => Promise<unknown>) {
    setBusy(true);
    setError("");
    try {
      await work();
      setData(await api<PriceFreeze[]>("/price-freezes"));
    } catch (e) {
      setError(toApiError(e).message);
    }
    setBusy(false);
  }

  if (!freezes) return null;
  return (
    <div className="rounded-xl bg-mist p-4">
      {mine ? (
        <>
          <p className="font-bold">
            Price frozen at {rupees(mine.price)} {unit}
          </p>
          <p className="text-sm text-muted">
            Until {day(mine.expiresAt)}, {time(mine.expiresAt)}. You pay this price, or today’s price if that is lower.
          </p>
          <button type="button" className="btn btn-plain mt-3" disabled={busy} onClick={() => run(() => api(`/price-freezes/${mine.id}`, "DELETE"))}>
            Remove the freeze
          </button>
        </>
      ) : (
        <>
          <p className="font-bold">Not ready to book?</p>
          <p className="text-sm text-muted">
            Freeze {rupees(price)} {unit} for 24 hours, free of charge. This keeps the price, but it does not hold a place for you.
          </p>
          <button type="button" className="btn btn-plain mt-3" disabled={busy} onClick={() => run(() => api("/price-freezes", "POST", target))}>
            Freeze this price
          </button>
        </>
      )}
      {error && <p role="alert" className="mt-2 text-sm font-semibold text-danger">{error}</p>}
    </div>
  );
}

// Shown above "My trips"
export function FrozenPrices() {
  const { data } = useApi<PriceFreeze[]>("/price-freezes");
  if (!data?.length) return null;
  return (
    <section className="mt-6">
      <h2 className="text-xl font-bold">Prices you froze</h2>
      <ul className="mt-3 grid gap-3 sm:grid-cols-2">
        {data.map((freeze) => {
          const query = freeze.type === "FLIGHT"
            ? `/book/flight?${new URLSearchParams({ flightId: freeze.targetId, cabin: freeze.option, seats: "1" })}`
            : `/hotels/${freeze.targetId}?${new URLSearchParams({ checkIn: freeze.checkIn!, checkOut: freeze.checkOut! })}`;
          return (
            <li key={freeze.id} className="card flex flex-wrap items-center justify-between gap-3 p-4">
              <div>
                <p className="font-bold">{freeze.title}</p>
                <p className="text-sm text-muted">
                  {rupees(freeze.price)} until {day(freeze.expiresAt)}, {time(freeze.expiresAt)}
                </p>
              </div>
              <Link href={query} className="btn btn-plain" aria-label={`Book ${freeze.title}`}>Book</Link>
            </li>
          );
        })}
      </ul>
    </section>
  );
}
