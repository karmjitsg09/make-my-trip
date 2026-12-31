"use client";

import Link from "next/link";
import { useId, useState } from "react";
import { api, toApiError } from "../lib/api";
import { useApi } from "../lib/hooks";
import { useSession } from "../lib/session";
import { cityPhoto } from "../lib/site";
import type { Recommendation } from "../lib/types";
import HotelPicture from "./HotelPicture";
import SaveButton from "./SaveButton";

// Suggestions from the user's own trips, saved places, similar travellers and their clicks below.
export default function Recommendations() {
  const { session } = useSession();
  const { data, setData } = useApi<Recommendation[]>(session ? "/recommendations" : null);
  const [message, setMessage] = useState("");
  const [hidden, setHidden] = useState(false);
  if (!session || !data) return null; // the rest of the home page works without this

  async function change(work: () => Promise<unknown>, text: string) {
    try {
      await work();
      setData(await api<Recommendation[]>("/recommendations"));
      setMessage(text);
    } catch (e) {
      setMessage(toApiError(e).message);
    }
  }

  async function mark(item: Recommendation, helpful: boolean) {
    const text = helpful ? "Thanks. We will show more like this." : `${item.title} is hidden. We will show fewer like this.`;
    await change(() => api("/recommendations/feedback", "POST", { type: item.type, id: item.id, helpful }), text);
    if (!helpful) setHidden(true);
  }

  return (
    <section className="mb-14">
      <div className="flex flex-wrap items-baseline justify-between gap-x-4">
        <h2 className="text-3xl">For you, {session.user.firstname}</h2>
        {hidden && (
          <button
            type="button"
            className="link min-h-11 cursor-pointer"
            onClick={() => change(() => api("/recommendations/feedback", "DELETE"), "Everything you hid is back.").then(() => setHidden(false))}
          >
            Show hidden ones again
          </button>
        )}
      </div>
      <p role="status" className="min-h-6 text-sm text-muted">{message}</p>
      {data.length === 0 && <p>You have seen all our suggestions.</p>}
      <ul className="mt-2 grid gap-5 sm:grid-cols-2 lg:grid-cols-3">
        {data.map((item) => (
          <Card key={item.type + item.id} item={item} onMark={(helpful) => mark(item, helpful)} />
        ))}
      </ul>
    </section>
  );
}

function Card({ item, onMark }: { item: Recommendation; onMark: (helpful: boolean) => void }) {
  const query = new URLSearchParams({ ...(item.fromCode && { from: item.fromCode }), ...(item.toCode && { to: item.toCode }) });
  const href = item.type === "HOTEL" ? `/hotels/${item.id}`
    : item.toCode ? `/flights?${query}` : `/hotels?${new URLSearchParams({ city: item.city })}`;
  const action = item.type === "HOTEL" ? "See rooms" : item.toCode ? "See flights" : "See hotels";
  return (
    <li className="card relative flex flex-col">
      {item.type === "HOTEL" ? (
        <>
          <HotelPicture src={item.image ?? undefined} name={item.title} alt="" className="h-48 w-full rounded-t-2xl" />
          <SaveButton type="HOTEL" targetId={item.id} name={item.title} className="absolute right-3 top-3" />
        </>
      ) : (
        <p
          aria-hidden
          className="flex h-48 items-end rounded-t-2xl bg-garnet bg-cover bg-center p-5 font-display text-4xl text-white"
          style={{ backgroundImage: `linear-gradient(transparent 35%, rgb(5 40 44 / 0.85)), url(${cityPhoto(item.city)})` }}
        >
          {item.city}
        </p>
      )}
      <div className="flex flex-1 flex-col gap-2 p-5">
        <p className="font-semibold text-peacock">{item.headline}</p>
        <h3 className="text-lg font-bold">
          {item.title}
          {item.type === "HOTEL" && <span className="font-normal text-muted">, {item.city}</span>}
        </h3>
        {item.text && <p className="line-clamp-2 text-sm">{item.text}</p>}
        <Why reasons={item.why} />
        <div className="mt-auto flex flex-wrap items-center gap-2 pt-2">
          <Link href={href} className="btn mr-auto max-sm:w-full" aria-label={`${action}: ${item.title}`}>{action}</Link>
          <button type="button" className="btn btn-plain px-3" aria-pressed={item.markedHelpful} aria-label={`Helpful: ${item.title}`} onClick={() => onMark(true)}>
            {item.markedHelpful ? "✓ Helpful" : "Helpful"}
          </button>
          <button type="button" className="btn btn-plain px-3" aria-label={`Not for me: ${item.title}`} onClick={() => onMark(false)}>
            Not for me
          </button>
        </div>
      </div>
    </li>
  );
}

// Opens with the mouse, the keyboard or a tap.
function Why({ reasons }: { reasons: string[] }) {
  const id = useId();
  const [hover, setHover] = useState(false);
  const [pinned, setPinned] = useState(false);
  const open = hover || pinned;
  return (
    <div className="relative" onMouseEnter={() => setHover(true)} onMouseLeave={() => setHover(false)}>
      <button
        type="button"
        className="link min-h-11 cursor-pointer text-sm"
        aria-expanded={open}
        aria-controls={id}
        onClick={() => setPinned(!pinned)}
        onBlur={() => setPinned(false)}
        onKeyDown={(e) => {
          if (e.key !== "Escape") return;
          setPinned(false);
          setHover(false);
        }}
      >
        Why this recommendation?
      </button>
      {open && (
        <div id={id} role="tooltip" className="absolute inset-x-0 bottom-full z-20 rounded-xl bg-ink p-4 text-sm text-white shadow-lg">
          <ul className="grid list-disc gap-1 pl-4">
            {reasons.map((reason) => <li key={reason}>{reason}</li>)}
          </ul>
        </div>
      )}
    </div>
  );
}
