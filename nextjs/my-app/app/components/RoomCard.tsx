"use client";

import { useState } from "react";
import { plural, rupees } from "../lib/format";
import type { RoomOffer } from "../lib/types";
import HotelPicture from "./HotelPicture";
import Room3D from "./Room3D";

type Props = { offer: RoomOffer; usual: boolean; children: React.ReactNode };

export default function RoomCard({ offer, usual, children }: Props) {
  const [show3D, setShow3D] = useState(false);
  return (
    <li className="card flex flex-col overflow-hidden">
      {show3D ? <Room3D name={offer.name} /> : (
        <HotelPicture src={offer.images?.[0]} alt={`Drawing of the ${offer.name} room`} className="h-40 w-full" />
      )}
      <div className="flex flex-1 flex-col gap-3 p-5">
        <div>
          <h3 className="text-lg font-bold">{offer.name}</h3>
          {usual && <p className="text-sm font-semibold text-good">✓ Your usual room</p>}
          <p className="text-sm text-muted">Fits up to {plural(offer.capacity, "guest")}</p>
        </div>
        <button type="button" className="btn btn-plain" aria-pressed={show3D} onClick={() => setShow3D(!show3D)} aria-label={`${show3D ? "Show the picture" : "Look around in 3D"}: ${offer.name}`}>
          {show3D ? "Show the picture" : "Look around in 3D"}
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
