import Link from "next/link";
import { SITE_NAME } from "../lib/site";

export default function Footer() {
  return (
    <footer className="mt-16 bg-night text-white">
      <div aria-hidden className="jaali h-10 border-b border-marigold/40" />
      <div className="mx-auto flex max-w-6xl flex-wrap items-end justify-between gap-x-10 gap-y-5 px-4 py-10 sm:px-6">
        <div className="max-w-md">
          <p className="font-display text-2xl text-brass">{SITE_NAME}</p>
          <p className="mt-2 text-sm text-white/80">
            A student internship project. The airlines, hotels and prices are made up, and no real tickets are sold.
          </p>
        </div>
        <nav aria-label="Footer" className="flex flex-wrap gap-x-6">
          <Link href="/flights" className="py-2.5 hover:text-brass">Flights</Link>
          <Link href="/hotels" className="py-2.5 hover:text-brass">Hotels</Link>
          <Link href="/status" className="py-2.5 hover:text-brass">Flight status</Link>
        </nav>
      </div>
    </footer>
  );
}
