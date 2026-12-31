"use client";

import { useState } from "react";
import FlightSearchForm from "./FlightSearchForm";
import HotelSearchForm from "./HotelSearchForm";

export default function SearchTabs() {
  const [tab, setTab] = useState<"flights" | "hotels">("flights");
  const style = (name: string) =>
    `min-h-12 cursor-pointer rounded-t-xl border-t-3 px-6 py-2 font-semibold ${
      tab === name ? "border-marigold bg-white text-ink" : "border-transparent bg-peacock text-white hover:text-brass"
    }`;

  return (
    <section aria-label="Search">
      <div className="flex gap-1">
        <button type="button" aria-pressed={tab === "flights"} className={style("flights")} onClick={() => setTab("flights")}>
          Flights
        </button>
        <button type="button" aria-pressed={tab === "hotels"} className={style("hotels")} onClick={() => setTab("hotels")}>
          Hotels
        </button>
      </div>
      <div className="rounded-2xl rounded-tl-none bg-white p-5 text-ink shadow-[0_30px_60px_-30px_rgb(5_40_44/0.8)] sm:p-7">
        {tab === "flights" ? <FlightSearchForm /> : <HotelSearchForm />}
      </div>
    </section>
  );
}
