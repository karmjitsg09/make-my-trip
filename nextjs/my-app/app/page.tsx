import Link from "next/link";
import Arch from "./components/Arch";
import HotelPicks from "./components/HotelPicks";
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
      <section className="relative overflow-hidden bg-night text-white">
        <div aria-hidden className="jaali absolute inset-y-0 right-0 w-full mask-l-from-10% mask-l-to-90% lg:w-3/5" />
        <div className="relative mx-auto max-w-6xl px-4 pb-14 pt-12 sm:px-6 sm:pt-16">
          <div className="grid items-center gap-10 lg:grid-cols-[1fr_22rem]">
            <div className="pb-10">
              <h1 className="max-w-2xl text-5xl leading-[1.05]! sm:text-7xl">
                Lunch in Delhi, <span className="text-brass">sunset in Goa.</span>
              </h1>
              <p className="mt-6 max-w-lg text-lg text-white/85">
                Search flights and hotels across India. We hold your seats or rooms for 10 minutes while you pay.
              </p>
            </div>
            <Arch src="/images/hero.jpg" label="A seaside resort at sunset, seen through a carved window" className="hidden w-full lg:block" />
          </div>
          <div className="relative lg:-mt-10">
            <SearchTabs />
          </div>
        </div>
      </section>

      <div className="page">
        <Recommendations />
        <h2 className="text-3xl">Direct flights</h2>
        <ul className="mt-5 grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
          {ROUTES.map((route) => (
            <li key={route.label}>
              <Link
                href={`/flights?from=${route.from}&to=${route.to}`}
                className="card group block p-5 transition-colors hover:border-marigold"
              >
                <span aria-hidden className="flex items-center gap-3 font-display text-2xl text-peacock">
                  {route.from}
                  <span className="h-px flex-1 bg-marigold" />
                  {route.to}
                </span>
                <strong className="mt-3 block">{route.label}</strong>
                <span className="text-sm text-muted">{route.time} non-stop</span>
              </Link>
            </li>
          ))}
        </ul>

        <h2 className="mb-5 mt-14 text-3xl">Top-rated stays</h2>
        <HotelPicks />
      </div>
    </>
  );
}
