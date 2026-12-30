"use client";

import { useState } from "react";
import { day, rupees, time } from "../lib/format";
import { useApi, useNow } from "../lib/hooks";
import type { PriceHistory } from "../lib/types";
import { ErrorBox, Loading } from "./Messages";

// How a price went up and down. Each step is one change.
export default function PriceGraph({ path }: { path: string }) {
  const { data, error, reload } = useApi<PriceHistory>(path, 15000);
  const now = useNow() * 1000;
  const [active, setActive] = useState<number | null>(null);
  if (error) return <ErrorBox error={error} onRetry={reload} />;
  if (!data || !now) return <Loading text="Loading prices…" />;
  const { changes, currentPrice } = data;
  if (changes.length === 0) return <p className="text-muted">The price has not changed so far. It is {rupees(currentPrice)}.</p>;

  const prices = changes.flatMap((change) => [change.oldPrice, change.newPrice]);
  const low = Math.min(...prices);
  const high = Math.max(...prices);
  const first = Date.parse(changes[0].at);
  const end = Math.max(now, Date.parse(changes[changes.length - 1].at) + 1);
  const start = first - (end - first) * 0.12;
  const x = (at: string) => ((Date.parse(at) - start) / (end - start)) * 100;
  // 12% of empty space above and below the line
  const y = (price: number) => (high === low ? 50 : 88 - ((price - low) / (high - low)) * 76);

  // The step line, cut where the sample prices stop
  const samples = changes.filter((change) => change.sample).length;
  const line = (from: number, to: number) => {
    const startX = from === 0 ? 0 : x(changes[from - 1].at);
    let d = `M ${startX} ${y(changes[from]?.oldPrice ?? currentPrice)}`;
    for (const change of changes.slice(from, to)) d += ` H ${x(change.at)} V ${y(change.newPrice)}`;
    return d + ` H ${to < changes.length ? x(changes[to].at) : 100}`;
  };
  const shown = active === null ? null : changes[active];

  function move(event: React.PointerEvent<HTMLDivElement>) {
    const box = event.currentTarget.getBoundingClientRect();
    const at = ((event.clientX - box.left) / box.width) * 100;
    const distance = changes.map((change) => Math.abs(x(change.at) - at));
    setActive(distance.indexOf(Math.min(...distance)));
  }

  return (
    <figure>
      <div className="flex gap-2 text-sm text-muted tabular-nums">
        <div aria-hidden className="relative h-44 w-16 shrink-0 text-right">
          <span className="absolute right-0 -translate-y-1/2" style={{ top: `${y(high)}%` }}>{rupees(high)}</span>
          {high !== low && <span className="absolute right-0 -translate-y-1/2" style={{ top: `${y(low)}%` }}>{rupees(low)}</span>}
        </div>
        <div className="relative h-44 min-w-0 flex-1 touch-pan-y border-b border-line" onPointerMove={move} onPointerDown={move} onPointerLeave={() => setActive(null)}>
          <svg viewBox="0 0 100 100" preserveAspectRatio="none" className="absolute inset-0 size-full" role="img" aria-label={`Price history. Lowest ${rupees(low)}, highest ${rupees(high)}, now ${rupees(currentPrice)}.`}>
            {[low, high].map((price) => (
              <path key={price} d={`M 0 ${y(price)} H 100`} className="stroke-line" strokeWidth="1" vectorEffect="non-scaling-stroke" />
            ))}
            {samples > 0 && <path d={line(0, samples)} fill="none" className="stroke-peacock" strokeWidth="2" strokeDasharray="5 4" vectorEffect="non-scaling-stroke" />}
            {samples < changes.length && <path d={line(samples, changes.length)} fill="none" className="stroke-peacock" strokeWidth="2" vectorEffect="non-scaling-stroke" />}
          </svg>
          {shown && (
            <>
              <span className="absolute inset-y-0 w-px bg-muted" style={{ left: `${x(shown.at)}%` }} />
              <span className="absolute size-3 -translate-x-1/2 -translate-y-1/2 rounded-full border-2 border-white bg-peacock" style={{ left: `${x(shown.at)}%`, top: `${y(shown.newPrice)}%` }} />
              <div className={`pointer-events-none absolute top-1 z-10 w-44 rounded-lg border border-line bg-white p-2 text-ink shadow-lg ${x(shown.at) > 50 ? "-translate-x-full" : ""}`} style={{ left: `calc(${x(shown.at)}% ${x(shown.at) > 50 ? "- 0.5rem" : "+ 0.5rem"})` }}>
                <strong className="block">{rupees(shown.newPrice)}</strong>
                before {rupees(shown.oldPrice)}
                <span className="block text-muted">{day(shown.at)}, {time(shown.at)}</span>
                <span className="block">{shown.reason}</span>
              </div>
            </>
          )}
        </div>
      </div>
      <div aria-hidden className="mt-1 flex justify-between pl-18 text-sm text-muted">
        <span>{day(new Date(start).toISOString())}</span>
        <span>Now</span>
      </div>
      <figcaption className="mt-2 text-sm">
        Now <strong>{rupees(currentPrice)}</strong>.
        {samples > 0 && " The dashed part is made-up sample data for this demo."}
        {samples > 0 && samples < changes.length && " The solid part is real."}
      </figcaption>
      <details className="mt-2 text-sm">
        <summary className="link cursor-pointer py-1">Show as a table</summary>
        <div className="overflow-x-auto">
          <table className="mt-2 w-full text-left tabular-nums">
            <thead>
              <tr className="border-b border-line"><th className="py-1 pr-3">When</th><th className="pr-3">From</th><th className="pr-3">To</th><th>Why</th></tr>
            </thead>
            <tbody>
              {changes.map((change) => (
                <tr key={change.at} className="border-b border-line">
                  <td className="py-1 pr-3">{day(change.at)}</td>
                  <td className="pr-3">{rupees(change.oldPrice)}</td>
                  <td className="pr-3">{rupees(change.newPrice)}</td>
                  <td>{change.reason}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </details>
    </figure>
  );
}
