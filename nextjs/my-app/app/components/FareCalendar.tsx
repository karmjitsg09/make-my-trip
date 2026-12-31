"use client";

import { useEffect, useRef } from "react";
import { rupees, shortDay } from "../lib/format";
import { useApi } from "../lib/hooks";
import type { FareDay } from "../lib/types";

// The cheapest price of each day around the chosen date. A click opens that day.
export default function FareCalendar({ query, date, onPick }: { query: string; date: string; onPick: (date: string) => void }) {
  const { data } = useApi<FareDay[]>(`/flights/fare-calendar?${query}`, 30000);
  const prices = data?.flatMap((fare) => fare.price ?? []) ?? [];
  const hidden = !data || prices.length < 2; // nothing to compare

  // On a phone the days don't all fit, so bring the chosen day to the middle.
  const list = useRef<HTMLUListElement>(null);
  useEffect(() => {
    const day = list.current?.querySelector<HTMLElement>("[aria-current]")?.parentElement;
    if (list.current && day) {
      list.current.scrollLeft = day.offsetLeft - list.current.offsetLeft - (list.current.clientWidth - day.offsetWidth) / 2;
    }
  }, [date, hidden]);

  if (hidden) return null;
  const lowest = Math.min(...prices);
  const reasons = [...new Set(data.flatMap((fare) => (fare.price !== null && fare.note) || []))];

  return (
    <section aria-label="Cheapest price of each day" className="card mb-5 p-4">
      <h2 className="font-bold">Cheapest price of each day</h2>
      <ul ref={list} className="-mx-1 mt-3 flex gap-2 overflow-x-auto px-1 pb-2 pt-1">
        {data.map((fare) => {
          const chosen = fare.date === date;
          return (
            <li key={fare.date} className="min-w-26 flex-1">
              <button
                type="button"
                disabled={fare.price === null}
                aria-current={chosen ? "date" : undefined}
                onClick={() => onPick(fare.date)}
                className={`flex h-full w-full cursor-pointer flex-col items-center rounded-xl border px-2 py-2.5 text-sm disabled:cursor-not-allowed ${
                  chosen ? "border-night bg-night text-white" : "border-line bg-white enabled:hover:border-marigold disabled:bg-mist disabled:text-muted"
                }`}
              >
                <span>{shortDay(fare.date)}</span>
                <strong className="text-base tabular-nums">{fare.price === null ? "No flights" : rupees(fare.price)}</strong>
                {fare.price === lowest && <span className={`font-semibold ${chosen ? "text-brass" : "text-good"}`}>Lowest</span>}
                {fare.price !== null && fare.note && <span className={chosen ? "text-white/85" : "text-muted"}>{fare.note.match(/\+\d+%/)?.[0]}</span>}
              </button>
            </li>
          );
        })}
      </ul>
      {reasons.length > 0 && <p className="mt-1 text-sm text-muted">Already in the price: {reasons.join(", ")}.</p>}
    </section>
  );
}
