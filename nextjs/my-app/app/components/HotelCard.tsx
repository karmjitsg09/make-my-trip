import Link from "next/link";
import { rupees } from "../lib/format";
import type { Hotel, ReviewSummary } from "../lib/types";
import HotelPicture from "./HotelPicture";
import { RatingLink } from "./Rating";
import SaveButton from "./SaveButton";

export function Stars({ count }: { count: number }) {
  return (
    <span role="img" aria-label={`${count} star hotel`} className="text-[#8a5a00]">
      {"★".repeat(count)}
    </span>
  );
}

// query carries the chosen dates and guests to the hotel page
export default function HotelCard({ hotel, query = "", rating }: { hotel: Hotel; query?: string; rating?: ReviewSummary }) {
  return (
    <li className="card group relative flex flex-col overflow-hidden">
      <SaveButton type="HOTEL" targetId={hotel.id} name={hotel.name} className="absolute right-3 top-3 z-10" />
      <div className="overflow-hidden border-b-2 border-marigold">
        <HotelPicture src={hotel.images[0]} name={hotel.name} alt="" className="h-56 w-full motion-safe:transition-transform motion-safe:duration-700 motion-safe:group-hover:scale-105" />
      </div>
      <div className="flex flex-1 flex-col p-5">
        <Stars count={hotel.starRating} />
        <h2 className="mt-1 text-xl">{hotel.name}</h2>
        <p className="text-sm text-muted">{hotel.address}</p>
        <RatingLink summary={rating} href={`/hotels/${hotel.id}${query}#reviews`} />
        <p className="mt-2 text-sm">{hotel.amenities.slice(0, 3).join(" · ")}</p>
        <div className="mt-auto flex flex-wrap items-end justify-between gap-3 pt-4">
          <p>
            <span className="text-sm text-muted">From</span>
            <br />
            <strong className="text-xl tabular-nums">{rupees(hotel.lowestPrice)}</strong>{" "}
            <span className="text-sm text-muted">a night</span>
          </p>
          <Link href={`/hotels/${hotel.id}${query}`} className="btn" aria-label={`See rooms at ${hotel.name}`}>
            See rooms
          </Link>
        </div>
      </div>
    </li>
  );
}
