"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import HotelPicture from "../components/HotelPicture";
import { Empty, ErrorBox, Loading } from "../components/Messages";
import SaveButton from "../components/SaveButton";
import { ApiError, toApiError } from "../lib/api";
import { day, rupees, time } from "../lib/format";
import { refreshSaved, savedKey, useSaved } from "../lib/saved";
import { cityPhoto } from "../lib/site";
import type { SavedItem } from "../lib/types";

export default function SavedList() {
  const items = useSaved();
  const [loaded, setLoaded] = useState(false);
  const [error, setError] = useState<ApiError | null>(null);

  useEffect(() => {
    refreshSaved().then(() => setLoaded(true)).catch((e) => setError(toApiError(e)));
  }, []);

  return (
    <div className="page max-w-3xl">
      {error && items.length === 0 && <ErrorBox error={error} />}
      {!error && !loaded && items.length === 0 && <Loading text="Loading your saved list…" />}
      {loaded && items.length === 0 && (
        <Empty title="Nothing saved yet">
          <p>Press the heart on a hotel or a flight to keep it here and follow its price.</p>
          <div className="mt-4 flex flex-wrap gap-3">
            <Link href="/hotels" className="btn">Find hotels</Link>
            <Link href="/flights" className="btn btn-plain">Find flights</Link>
          </div>
        </Empty>
      )}
      <ul className="grid gap-4">
        {items.map((item) => <Row key={savedKey(item)} item={item} />)}
      </ul>
    </div>
  );
}

function Row({ item }: { item: SavedItem }) {
  const flight = item.type === "FLIGHT";
  const href = flight
    ? `/book/flight?${new URLSearchParams({ flightId: item.targetId, cabin: item.cabin ?? "", seats: "1" })}`
    : `/hotels/${item.targetId}`;
  return (
    <li className="card grid overflow-hidden sm:grid-cols-[12rem_1fr]">
      <HotelPicture src={(flight ? cityPhoto(item.city) : item.image) ?? undefined} name={item.title} alt="" className="h-40 w-full sm:h-full" />
      <div className="grid gap-3 p-5">
        <div className="flex items-start justify-between gap-3">
          <div>
            <h2 className="text-lg font-bold">{item.title}</h2>
            <p className="text-muted">
              {item.departureTime ? `${day(item.departureTime)}, ${time(item.departureTime)}` : item.city}
            </p>
          </div>
          <SaveButton type={item.type} targetId={item.targetId} name={item.title} />
        </div>
        <div className="flex flex-wrap items-end justify-between gap-3">
          {item.priceNow === null ? (
            <p className="font-semibold text-danger">Not available now</p>
          ) : (
            <div>
              <p>
                <strong className="text-xl tabular-nums">{rupees(item.priceNow)}</strong>{" "}
                <span className="text-sm text-muted">{flight ? "a seat" : "a night"}</span>
              </p>
              <PriceChange change={item.priceNow - item.savedPrice} />
            </div>
          )}
          {item.priceNow !== null && (
            <Link href={href} className="btn" aria-label={`${flight ? "Book" : "See rooms at"} ${item.title}`}>
              {flight ? "Book" : "See rooms"}
            </Link>
          )}
        </div>
      </div>
    </li>
  );
}

function PriceChange({ change }: { change: number }) {
  if (change === 0) return <p className="text-sm text-muted">Same price as when you saved it</p>;
  return (
    <p className={`text-sm font-semibold ${change < 0 ? "text-good" : "text-danger"}`}>
      {rupees(Math.abs(change))} {change < 0 ? "less" : "more"} than when you saved it
    </p>
  );
}
