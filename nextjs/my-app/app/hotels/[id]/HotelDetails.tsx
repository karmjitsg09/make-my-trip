"use client";

import Link from "next/link";
import { useEffect } from "react";
import { Field, SelectField } from "../../components/Field";
import { Stars } from "../../components/HotelCard";
import HotelPicture, { isDrawing } from "../../components/HotelPicture";
import { ErrorBox, Loading } from "../../components/Messages";
import { RatingLink } from "../../components/Rating";
import Reviews from "../../components/Reviews";
import RoomCard from "../../components/RoomCard";
import SaveButton from "../../components/SaveButton";
import { addDays, day, plural } from "../../lib/format";
import { useApi, useToday } from "../../lib/hooks";
import type { Hotel, RoomOffer } from "../../lib/types";
import { useFilters } from "../../lib/useFilters";
import { usePreferences } from "../../lib/usePreferences";
import { useRatings } from "../../lib/useRatings";

export default function HotelDetails({ id }: { id: string }) {
  const { get, setFilters } = useFilters();
  const today = useToday();
  const checkIn = get("checkIn") || addDays(today, 7);
  const checkOut = get("checkOut") > checkIn ? get("checkOut") : addDays(checkIn, 2);
  const guests = Math.min(Math.max(Number(get("guests")) || 2, 1), 30);
  const rooms = Math.min(Math.max(Number(get("rooms")) || 1, 1), 10);

  const { data: hotel, error, reload } = useApi<Hotel>(`/hotels/${encodeURIComponent(id)}`);
  const ratingOf = useRatings("HOTEL", [id]);

  // The reviews are not on the page yet when a "4 reviews" link opens it, so we jump there after loading.
  const loaded = Boolean(hotel);
  useEffect(() => {
    if (loaded && window.location.hash === "#reviews") document.getElementById("reviews")?.scrollIntoView();
  }, [loaded]);

  // Asked again every few seconds, so prices and free rooms stay up to date.
  const offers = useApi<RoomOffer[]>(today ? `/hotels/${encodeURIComponent(id)}/rooms?${new URLSearchParams({ checkIn, checkOut })}` : null, 10000);
  const { preferences } = usePreferences();

  if (error) return <ErrorBox error={error} onRetry={reload} />;
  if (!hotel) return <Loading text="Loading hotel…" />;

  function roomAction(room: RoomOffer) {
    if (room.freeRooms === 0) return <p className="font-semibold text-danger">Full on these dates</p>;
    if (room.freeRooms < rooms) return <p className="text-sm font-semibold text-danger">Not enough rooms on these dates</p>;
    if (guests > room.capacity * rooms) {
      return <p className="text-sm font-semibold text-danger">Too small for {plural(guests, "guest")}. Add another room.</p>;
    }
    const query = new URLSearchParams({
      hotelId: id,
      room: room.name,
      checkIn,
      checkOut,
      rooms: String(rooms),
      guests: String(guests),
    });
    return (
      <Link href={`/book/hotel?${query}`} className="btn" aria-label={`Book ${room.name}`}>
        Book
      </Link>
    );
  }

  return (
    <>
      <Stars count={hotel.starRating} />
      <div className="flex items-start justify-between gap-4">
        <h1 className="text-4xl sm:text-5xl">{hotel.name}</h1>
        <SaveButton type="HOTEL" targetId={id} name={hotel.name} />
      </div>
      <p className="text-muted">
        {hotel.address}
      </p>
      <RatingLink summary={ratingOf(id)} href="#reviews" />
      <HotelPicture src={hotel.images[0]} name={hotel.name} alt={isDrawing(hotel.images[0]) ? `A hotel like ${hotel.name}` : hotel.name} className="mt-5 h-64 w-full rounded-2xl border-b-2 border-marigold sm:h-[28rem]" />
      {isDrawing(hotel.images[0]) && <p className="mt-2 text-sm text-muted">A photo of a similar hotel. This demo hotel is made up.</p>}
      {hotel.description && <p className="mt-5 max-w-prose">{hotel.description}</p>}
      <ul className="mt-4 flex flex-wrap gap-2">
        {hotel.amenities.map((name) => (
          <li key={name} className="rounded-full border border-line bg-white px-3 py-1 text-sm">
            {name}
          </li>
        ))}
      </ul>

      <h2 className="mt-8 text-2xl font-bold">Choose your dates</h2>
      <div className="card mt-3 grid gap-4 p-5 sm:grid-cols-2 lg:grid-cols-4">
        <Field
          label="Check-in"
          type="date"
          min={today}
          value={checkIn}
          onChange={(e) => e.target.value && setFilters({ checkIn: e.target.value }, true)}
        />
        <Field
          label="Check-out"
          type="date"
          min={addDays(checkIn, 1)}
          max={addDays(checkIn, 30)}
          value={checkOut}
          onChange={(e) => e.target.value && setFilters({ checkOut: e.target.value }, true)}
        />
        <SelectField label="Guests" value={guests} onChange={(e) => setFilters({ guests: e.target.value }, true)}>
          {Array.from({ length: 30 }, (_, i) => (
            <option key={i}>{i + 1}</option>
          ))}
        </SelectField>
        <SelectField label="Rooms" value={rooms} onChange={(e) => setFilters({ rooms: e.target.value }, true)}>
          {Array.from({ length: 10 }, (_, i) => (
            <option key={i}>{i + 1}</option>
          ))}
        </SelectField>
      </div>

      <h2 className="mt-8 text-2xl font-bold">Rooms</h2>
      {today && (
        <p className="text-muted">
          {day(checkIn)} to {day(checkOut)}
        </p>
      )}
      {offers.error && (
        <div className="mt-3">
          <ErrorBox error={offers.error} />
        </div>
      )}
      {!offers.error && !offers.data && <Loading text="Checking dates…" />}
      <ul className="mt-3 grid items-start gap-5 sm:grid-cols-2 lg:grid-cols-3">
        {offers.data?.map((offer) => (
          <RoomCard key={offer.name} offer={offer} usual={offer.name === preferences.roomTypeName}>
            {roomAction(offer)}
          </RoomCard>
        ))}
      </ul>

      <h2 id="reviews" className="mb-3 mt-10 scroll-mt-4 text-2xl font-bold">Reviews</h2>
      <Reviews type="HOTEL" target={id} />
    </>
  );
}
