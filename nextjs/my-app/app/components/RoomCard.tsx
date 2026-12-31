"use client";

import { useState } from "react";
import { plural, rupees } from "../lib/format";
import type { RoomOffer } from "../lib/types";
import HotelPicture from "./HotelPicture";
import { roomKind } from "./Room3D";
import RoomView from "./RoomView";

type Props = { offer: RoomOffer; usual: boolean; children: React.ReactNode };

export default function RoomCard({ offer, usual, children }: Props) {
  const [inside, setInside] = useState(false);
  // The demo rooms only have a simple drawing, so we show a photo of a similar room instead.
  const own = offer.images?.[0];
  const demo = !own || own.startsWith("/images/hotels/room-");
  const picture = demo ? `/images/rooms/room-${roomKind(offer.name)}.jpg` : own;
  return (
    <li className="card flex flex-col overflow-hidden">
      {inside ? <RoomView name={offer.name} /> : (
        <HotelPicture src={picture} alt={demo ? `A room like the ${offer.name}` : `The ${offer.name} room`} className="h-56 w-full" />
      )}
      <div className="flex flex-1 flex-col gap-3 p-5">
        <div>
          <h3 className="font-display text-xl">{offer.name}</h3>
          {usual && <p className="text-sm font-semibold text-good">✓ Your usual room</p>}
          <p className="text-sm text-muted">Fits up to {plural(offer.capacity, "guest")}</p>
        </div>
        <button type="button" className="btn btn-plain" onClick={() => setInside(!inside)} aria-label={`${inside ? "Close the room view" : "Look around the room"}: ${offer.name}`}>
          {inside ? "Close the room view" : "Look around the room"}
        </button>
        <div>
          <p>
            <strong className="text-xl tabular-nums">{rupees(offer.pricePerNight)}</strong>{" "}
            <span className="text-sm text-muted">a room, each night</span>
          </p>
          {offer.adjustments.map((line) => (
            <p key={line.label} className="text-sm text-muted">
              {line.label}: +{rupees(line.amount)}
            </p>
          ))}
          {offer.freeRooms > 0 && (
            <p className={`text-sm ${offer.freeRooms <= 3 ? "font-semibold text-danger" : "text-muted"}`}>
              {plural(offer.freeRooms, "room")} left
            </p>
          )}
        </div>
        <div className="mt-auto grid">{children}</div>
      </div>
    </li>
  );
}
