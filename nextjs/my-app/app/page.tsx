import Link from "next/link";
import Destinations from "./components/Destinations";
import HotelPicks from "./components/HotelPicks";
import { Backdrop } from "./components/PageBanner";
import Recommendations from "./components/Recommendations";
import SearchTabs from "./components/SearchTabs";

const ROUTES = [
  { from: "DEL", to: "GOI", label: "Delhi to Goa", time: "2h 35m" },
  { from: "BOM", to: "BLR", label: "Mumbai to Bengaluru", time: "1h 45m" },
  { from: "MAA", to: "CCU", label: "Chennai to Kolkata", time: "2h 20m" },
  { from: "HYD", to: "DEL", label: "Hyderabad to Delhi", time: "2h 15m" },
];

export default function Home() {
  return (
    <>
      <section className="relative isolate overflow-hidden border-b-2 border-marigold bg-night text-white">
        <Backdrop photo="home" shade="bg-linear-to-b from-night/75 via-night/40 to-night/80" />
        <div className="mx-auto max-w-6xl px-4 pb-12 pt-16 sm:px-6 sm:pb-16 sm:pt-28">
          <h1 className="max-w-3xl text-5xl leading-[1.05]! sm:text-7xl">
            Lunch in Delhi, <span className="text-brass">sunset in Goa.</span>
          </h1>
          <p className="mb-10 mt-6 max-w-lg text-lg text-white/90 sm:mb-16">
            Search flights and hotels across India. We hold your seats or rooms for 10 minutes while you pay.
          </p>
          <SearchTabs />
        </div>
      </section>

      <div className="page pt-12">
        <Recommendations />
        <Destinations />
      </div>

      <section className="relative isolate mt-10 overflow-hidden bg-night text-white">
        <Backdrop photo="flights" shade="bg-night/35" />
        <div className="mx-auto max-w-6xl px-4 py-14 sm:px-6">
          <h2 className="text-3xl">Direct flights</h2>
          <ul className="mt-5 grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
            {ROUTES.map((route) => (
              <li key={route.label}>
                <Link
                  href={`/flights?from=${route.from}&to=${route.to}`}
                  className="group block rounded-2xl border border-marigold/50 bg-night/80 p-5 transition-colors hover:border-brass"
                >
                  <span aria-hidden className="flex items-center gap-3 font-display text-2xl text-brass">
                    {route.from}
                    <span className="h-px flex-1 bg-marigold" />
                    {route.to}
                  </span>
                  <strong className="mt-3 block">{route.label}</strong>
                  <span className="text-sm text-white/80">{route.time} non-stop</span>
                </Link>
              </li>
            ))}
          </ul>
        </div>
      </section>

      <div className="page pt-14">
        <h2 className="mb-5 text-3xl">Top-rated stays</h2>
        <HotelPicks />
      </div>
    </>
  );
}
