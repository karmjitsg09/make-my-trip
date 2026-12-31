"use client";

import Link from "next/link";
import { useState } from "react";
import { cityPhoto, PLACES } from "../lib/site";
import Arch from "./Arch";

const INTERESTS = [...new Set(PLACES.flatMap((place) => place.tags))];

// Ideas for people who don't know yet where to go. Works without logging in.
export default function Destinations() {
  const [interest, setInterest] = useState("");
  const shown = PLACES.filter((place) => !interest || place.tags.includes(interest));

  return (
    <section>
      <h2 className="text-3xl">Where to next?</h2>
      <div role="group" aria-label="What do you like?" className="mt-4 flex flex-wrap gap-2">
        {["", ...INTERESTS].map((name) => (
          <button
            key={name}
            type="button"
            aria-pressed={interest === name}
            onClick={() => setInterest(name)}
            className={`min-h-11 cursor-pointer rounded-full border px-4 font-semibold first-letter:uppercase ${
              interest === name ? "border-night bg-night text-brass" : "border-line bg-white text-peacock hover:border-marigold"
            }`}
          >
            {name || "Everything"}
          </button>
        ))}
      </div>
      <ul className="mt-7 grid grid-cols-2 gap-x-5 gap-y-9 lg:grid-cols-4">
        {shown.map((place) => (
          <li key={place.city} className="group">
            <Arch src={cityPhoto(place.city)!} />
            <h3 className="mt-3 font-display text-2xl text-garnet">{place.city}</h3>
            <p className="text-sm text-muted">{place.text}</p>
            <p className="flex flex-wrap gap-x-5">
              {place.code && (
                <Link href={`/flights?to=${place.code}`} className="link py-2.5" aria-label={`Flights to ${place.city}`}>
                  Flights
                </Link>
              )}
              <Link href={`/hotels?city=${place.city}`} className="link py-2.5" aria-label={`Hotels in ${place.city}`}>
                Hotels
              </Link>
            </p>
          </li>
        ))}
      </ul>
    </section>
  );
}
