"use client";

import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { Empty, ErrorBox, FormError, Loading } from "../../components/Messages";
import PriceNotes from "../../components/PriceNotes";
import RoomView from "../../components/RoomView";
import RefundPolicy from "../../components/RefundPolicy";
import SaveChoice from "../../components/SaveChoice";
import TravellerFields, { readTravellers } from "../../components/TravellerFields";
import { day, nightsBetween, plural, rupees } from "../../lib/format";
import { useApi } from "../../lib/hooks";
import type { Hotel, RoomOffer } from "../../lib/types";
import { useBooking } from "../../lib/useBooking";
import { usePreferences } from "../../lib/usePreferences";

export default function BookHotel() {
  const params = useSearchParams();
  const hotelId = params.get("hotelId");
  const checkIn = params.get("checkIn");
  const checkOut = params.get("checkOut");
  const roomCount = Math.min(Math.max(Number(params.get("rooms")) || 1, 1), 10);
  const guests = Math.min(Math.max(Number(params.get("guests")) || 1, 1), 30);
  const isDay = (value: string | null) => /^\d{4}-\d{2}-\d{2}$/.test(value ?? "");
  const complete = Boolean(hotelId && isDay(checkIn) && isDay(checkOut));
  const path = complete ? `/hotels/${encodeURIComponent(hotelId!)}` : null;
  const { data: hotel, error: hotelError, reload } = useApi<Hotel>(path);
  // Asked again every few seconds, so the price and the free rooms stay up to date.
  const offers = useApi<RoomOffer[]>(path && `${path}/rooms?${new URLSearchParams({ checkIn: checkIn!, checkOut: checkOut! })}`, 10000);
  const { preferences, save } = usePreferences();
  const { book, busy, error } = useBooking();
  const room = offers.data?.find((r) => r.name === params.get("room"));

  function submit(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const travellers = readTravellers(new FormData(event.currentTarget), guests);
    book("/bookings/hotels", { hotelId, roomTypeName: room?.name, checkIn, checkOut, roomCount, travellers });
  }

  const loadError = hotelError ?? offers.error;
  if (loadError) return <div className="page"><ErrorBox error={loadError} onRetry={() => { reload(); offers.reload(); }} /></div>;
  if (complete && (!hotel || !offers.data)) return <div className="page"><Loading text="Loading hotel…" /></div>;
  if (!hotel || !room) {
    return (
      <div className="page">
        <Empty title="Choose a room first">
          <Link href="/hotels" className="link">Search hotels</Link>
        </Empty>
      </div>
    );
  }

  const nights = nightsBetween(checkIn!, checkOut!);
  const upgrades = offers.data!.filter((r) =>
    r.stayPrice > room.stayPrice && r.freeRooms >= roomCount && r.capacity * roomCount >= guests);

  return (
    <div className="page max-w-3xl">
      <h1 className="text-4xl">Who is staying?</h1>
      <section aria-label="Your stay" className="card mt-5 p-5">
        <h2 className="text-lg font-bold">{hotel.name}</h2>
        <p className="text-muted">
          {day(checkIn!)} to {day(checkOut!)}
        </p>
        <p className="mt-4 border-t border-line pt-4">
          {room.name}, {plural(roomCount, "room")}, {plural(guests, "guest")}. <strong>{rupees(room.stayPrice)}</strong>{" "}
          a room for {plural(nights, "night")}, before taxes and fees.
        </p>
        <PriceNotes
          key={room.name}
          target={{ type: "HOTEL", targetId: hotel.id, option: room.name, checkIn, checkOut }}
          price={room.stayPrice}
          standardPrice={room.standardPrice * nights}
          adjustments={room.adjustments}
          unit={`a room for ${plural(nights, "night")}`}
          historyPath={`${path}/price-history?${new URLSearchParams({ room: room.name, date: checkIn! })}`}
          historyTitle="See how the price of the first night changed"
        />
        <div className="mt-4">
          <SaveChoice
            label={`Save ${room.name} as my usual room`}
            saved={preferences.roomTypeName === room.name}
            onSave={() => save({ roomTypeName: room.name })}
          />
        </div>
      </section>

      <section aria-label="Look around the room" className="card mt-5 overflow-hidden">
        <h2 className="p-5 text-lg font-bold">Look around: {room.name}</h2>
        <RoomView key={room.name} name={room.name} large />
        <div className="grid p-5 pt-2">
          <a href="#travellers" className="btn btn-accent">Book this room</a>
        </div>
      </section>

      {upgrades.length > 0 && (
        <section aria-label="Upgrades" className="mt-5 grid gap-3 sm:grid-cols-2">
          {upgrades.map((r) => (
            <div key={r.name} className="card flex flex-wrap items-center justify-between gap-3 border-marigold p-4">
              <p>
                <strong className="block">{r.name}</strong>
                +{rupees(r.stayPrice - room.stayPrice)} a room for the stay
              </p>
              <Link
                href={`/book/hotel?${new URLSearchParams({ hotelId: hotel.id, room: r.name, checkIn: checkIn!, checkOut: checkOut!, rooms: String(roomCount), guests: String(guests) })}`}
                replace
                scroll={false}
                className="btn btn-plain"
                aria-label={`Upgrade to ${r.name}`}
              >
                Upgrade
              </Link>
            </div>
          ))}
        </section>
      )}

      <form id="travellers" onSubmit={submit} noValidate className="mt-6 grid scroll-mt-4 gap-5">
        <TravellerFields count={guests} error={error} />
        <RefundPolicy type="HOTEL" />
        <FormError error={error} />
        <p className="text-muted">You’ll see the full price next. Your rooms are then held for 10 minutes.</p>
        <button className="btn btn-accent" disabled={busy}>
          {busy ? "Holding your rooms…" : "Hold rooms and see price"}
        </button>
      </form>
    </div>
  );
}
