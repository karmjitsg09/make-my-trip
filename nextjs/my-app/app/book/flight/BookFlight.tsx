"use client";

import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { useState } from "react";
import { FlightRoute } from "../../components/FlightCard";
import { Empty, ErrorBox, FormError, Loading } from "../../components/Messages";
import PriceNotes from "../../components/PriceNotes";
import RefundPolicy from "../../components/RefundPolicy";
import SaveChoice from "../../components/SaveChoice";
import SeatMap from "../../components/SeatMap";
import TravellerFields, { readTravellers } from "../../components/TravellerFields";
import { CABIN_NAMES, day, plural, rupees } from "../../lib/format";
import { useApi } from "../../lib/hooks";
import { POSITION_NAMES, usualSeats } from "../../lib/seats";
import type { Flight, SeatMap as SeatMapData } from "../../lib/types";
import { useBooking } from "../../lib/useBooking";
import { usePreferences } from "../../lib/usePreferences";

export default function BookFlight() {
  const params = useSearchParams();
  const flightId = params.get("flightId");
  const count = Math.min(Math.max(Number(params.get("seats")) || 1, 1), 9);
  const path = flightId ? `/flights/${encodeURIComponent(flightId)}` : null;
  // Asked again every few seconds, so the price and the free seats stay up to date.
  const { data: flight, error: loadError, reload } = useApi<Flight>(path, 15000);
  const { data: map } = useApi<SeatMapData>(path && `${path}/seats`, 5000);
  const { preferences, save } = usePreferences();
  const { book, busy, error } = useBooking();
  const [picked, setPicked] = useState<string[] | null>(null); // null: nothing clicked yet
  const [seatError, setSeatError] = useState("");

  const cabin = flight?.cabins.find((c) => c.type === params.get("cabin"));
  const cabinSeats = map?.cabins.find((c) => c.type === cabin?.type);
  const allSeats = cabinSeats?.seats ?? [];
  const usual = usualSeats(allSeats, count, preferences.seatPosition);
  const wanted = picked ?? usual;
  // While a booking is being made, our own seats already count as taken.
  const lost = busy ? [] : wanted.filter((number) => allSeats.find((seat) => seat.number === number)?.taken);
  const seats = wanted.filter((number) => !lost.includes(number));
  const chosen = seats.map((number) => allSeats.find((seat) => seat.number === number)!);
  const fees = chosen.reduce((sum, seat) => sum + seat.fee, 0);

  function submit(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (seats.length > 0 && seats.length < count) {
      setSeatError(`Choose ${plural(count - seats.length, "more seat", "more seats")}, or clear your seats.`);
      document.getElementById("seats")?.scrollIntoView();
      return;
    }
    const travellers = readTravellers(new FormData(event.currentTarget), count);
    book("/bookings/flights", { flightId, cabinType: cabin?.type, seatCount: count, travellers, seats });
  }

  if (loadError) return <div className="page"><ErrorBox error={loadError} onRetry={reload} /></div>;
  if (flightId && !flight) return <div className="page"><Loading text="Loading flight…" /></div>;
  if (!flight || !cabin) {
    return (
      <div className="page">
        <Empty title="Choose a flight first">
          <Link href="/flights" className="link">Search flights</Link>
        </Empty>
      </div>
    );
  }

  const upgrades = flight.cabins.filter((c) => c.price > cabin.price && c.availableSeats >= count);
  const position = chosen[0]?.position;

  return (
    <div className="page max-w-3xl">
      <h1 className="text-4xl">Who is flying?</h1>
      <section aria-label="Your flight" className="card mt-5 p-5">
        <p className="mb-4 flex flex-wrap justify-between gap-2">
          <strong>
            {flight.airline} {flight.flightNumber}
          </strong>
          <span className="text-muted">{day(flight.departureTime)}</span>
        </p>
        <FlightRoute flight={flight} />
        <p className="mt-4 border-t border-line pt-4">
          {CABIN_NAMES[cabin.type]}, {plural(count, "seat")}. <strong>{rupees(cabin.price)}</strong> each, before taxes
          and fees.
        </p>
        <PriceNotes
          key={cabin.type}
          target={{ type: "FLIGHT", targetId: flight.id, option: cabin.type, checkIn: null, checkOut: null }}
          price={cabin.price}
          standardPrice={cabin.standardPrice}
          adjustments={cabin.adjustments}
          unit="a seat"
          historyPath={`${path}/price-history?cabin=${cabin.type}`}
          historyTitle="See how this price changed"
        />
      </section>

      {upgrades.length > 0 && (
        <section aria-label="Upgrades" className="mt-5 grid gap-3 sm:grid-cols-2">
          {upgrades.map((c) => (
            <div key={c.type} className="card flex flex-wrap items-center justify-between gap-3 border-marigold p-4">
              <p>
                <strong className="block">{CABIN_NAMES[c.type]}</strong>
                +{rupees(c.price - cabin.price)} a seat
              </p>
              <Link
                href={`/book/flight?${new URLSearchParams({ flightId: flight.id, cabin: c.type, seats: String(count) })}`}
                replace
                scroll={false}
                className="btn btn-plain"
                onClick={() => setPicked(null)}
                aria-label={`Upgrade to ${CABIN_NAMES[c.type]}`}
              >
                Upgrade
              </Link>
            </div>
          ))}
        </section>
      )}

      <form onSubmit={submit} noValidate className="mt-6 grid grid-cols-1 gap-5">
        <TravellerFields count={count} error={error} />

        <section id="seats" className="card scroll-mt-4 p-4 sm:p-5">
          <h2 className="text-xl font-bold">Choose your {count === 1 ? "seat" : "seats"} (optional)</h2>
          <p className="mb-4 text-muted">
            {cabinSeats ? `${cabinSeats.availableSeats} seats left. ` : ""}Without a choice, you get a seat at check-in.
          </p>
          {cabinSeats ? (
            <SeatMap
              cabin={cabinSeats}
              count={count}
              chosen={seats}
              onChange={(next) => {
                setPicked(next);
                setSeatError("");
              }}
            />
          ) : (
            <Loading text="Loading the seat map…" />
          )}
          <div role="status" className="mt-4">
            {lost.length > 0 && (
              <p className="font-semibold text-danger">Someone has just taken {lost.join(", ")}. Please choose again.</p>
            )}
            {chosen.length > 0 ? (
              <p>
                {chosen.map((seat, i) => (
                  <span key={seat.number} className="block">
                    Traveller {i + 1}: <strong>{seat.number}</strong>, {POSITION_NAMES[seat.position].toLowerCase()}
                    {seat.fee > 0 && `, +${rupees(seat.fee)}`}
                  </span>
                ))}
                {fees > 0 && <strong>Seats add {rupees(fees)} before taxes.</strong>}
                {!picked && <span className="block text-sm text-muted">Picked from your usual choice.</span>}
              </p>
            ) : (
              <p>No seats chosen.</p>
            )}
          </div>
          {seatError && <p role="alert" className="mt-2 font-semibold text-danger">{seatError}</p>}
          {position && (
            <div className="mt-3 flex flex-wrap items-center gap-3">
              <button type="button" className="btn btn-plain" onClick={() => { setPicked([]); setSeatError(""); }}>
                Clear seats
              </button>
              <SaveChoice
                label={`Save ${POSITION_NAMES[position].toLowerCase()}, ${CABIN_NAMES[cabin.type]} as my usual choice`}
                saved={preferences.seatPosition === position && preferences.cabinType === cabin.type}
                onSave={() => save({ seatPosition: position, cabinType: cabin.type })}
              />
            </div>
          )}
        </section>

        <RefundPolicy type="FLIGHT" />
        <FormError error={error} />
        <p className="text-muted">You’ll see the full price next. Your seats are then held for 10 minutes.</p>
        <button className="btn btn-accent" disabled={busy}>
          {busy ? "Holding your seats…" : "Hold seats and see price"}
        </button>
      </form>
    </div>
  );
}
