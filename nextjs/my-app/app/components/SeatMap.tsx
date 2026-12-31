"use client";

import { Fragment } from "react";
import { rupees } from "../lib/format";
import { POSITION_NAMES } from "../lib/seats";
import type { CabinSeats, Seat, SeatKind } from "../lib/types";

const KINDS: Record<SeatKind, { name: string; picture: string }> = {
  STANDARD: { name: "Standard", picture: "standard" },
  PREFERRED: { name: "Preferred, near the front", picture: "preferred" },
  EXTRA_LEGROOM: { name: "Extra legroom", picture: "legroom" },
};

type Props = { cabin: CabinSeats; count: number; chosen: string[]; onChange: (seats: string[]) => void };

export default function SeatMap({ cabin, count, chosen, onChange }: Props) {
  const business = cabin.type === "BUSINESS";
  const letters = cabin.letters.split("");
  const half = letters.length / 2;
  const rows = new Map<number, Seat[]>();
  for (const seat of cabin.seats) rows.set(seat.row, [...(rows.get(seat.row) ?? []), seat]);
  const kinds = (Object.keys(KINDS) as SeatKind[]).filter((kind) => cabin.seats.some((seat) => seat.kind === kind));

  // The widths match the cabin picture: a wall, seats, the aisle, seats and a wall.
  const side = `repeat(${half}, minmax(0, ${business ? 78 : 56}fr))`;
  const columns = `minmax(0, 25fr) ${side} minmax(0, ${business ? 74 : 50}fr) ${side} minmax(0, 25fr)`;

  // Choosing one seat too many swaps the first choice.
  function toggle(number: string) {
    if (chosen.includes(number)) onChange(chosen.filter((seat) => seat !== number));
    else onChange([...chosen, number].slice(-count));
  }

  return (
    <div>
      <ul className="flex flex-wrap gap-x-5 gap-y-2 text-sm">
        {kinds.map((kind) => {
          const fee = cabin.seats.find((seat) => seat.kind === kind)!.fee;
          return (
            <LegendItem key={kind} business={business} picture={KINDS[kind].picture}>
              {KINDS[kind].name}, {fee ? `+${rupees(fee)}` : "no extra cost"}
            </LegendItem>
          );
        })}
        <LegendItem business={business} picture="chosen">Your choice</LegendItem>
        <LegendItem business={business} picture="taken">Taken</LegendItem>
      </ul>

      <div role="group" aria-label="Seat map" className="mx-auto mt-5 max-h-144 max-w-md overflow-y-auto">
        <div className="rounded-t-[50%_9rem] bg-linear-to-r from-[#aeb9ba] via-white to-[#aeb9ba] px-2">
          <p className="pb-5 pt-16 text-center text-sm font-semibold text-ink">Front of the plane</p>
          <div className="grid gap-1 border-t-8 border-[#8d999b] bg-night bg-[url(/images/seats/cabin.webp)] bg-size-[100%_auto] bg-repeat-y pb-4 pt-6">
            {[...rows].map(([row, seats], i) => (
              <Fragment key={row}>
                {/* The backend gives extra legroom to the first row and to the exit row */}
                {i > 0 && seats[0].kind === "EXTRA_LEGROOM" && (
                  <p className="flex justify-between px-[7%] pb-3 pt-4 text-xs font-bold text-white">
                    <span className="bg-good px-2 py-0.5">← Exit</span>
                    <span aria-hidden className="bg-good px-2 py-0.5">Exit →</span>
                  </p>
                )}
                <div className="grid items-center" style={{ gridTemplateColumns: columns }}>
                  <span />
                  {letters.map((letter, column) => {
                    const seat = seats.find((s) => s.letter === letter);
                    return (
                      <Fragment key={letter}>
                        {column === half && <span className="text-center text-sm font-semibold text-white">{row}</span>}
                        {seat ? (
                          <SeatButton seat={seat} business={business} chosen={chosen.includes(seat.number)} onClick={() => toggle(seat.number)} />
                        ) : (
                          <span />
                        )}
                      </Fragment>
                    );
                  })}
                </div>
              </Fragment>
            ))}
          </div>
        </div>
      </div>
    </div>
  );
}

const picture = (business: boolean, name: string) => ({
  backgroundImage: `url(/images/seats/${business ? "business" : "economy"}-${name}.webp)`,
});

function LegendItem({ business, picture: name, children }: { business: boolean; picture: string; children: React.ReactNode }) {
  return (
    <li className="flex items-center gap-2">
      <span aria-hidden className="h-10 w-7 bg-night bg-contain bg-center bg-no-repeat" style={picture(business, name)} />
      <span>{children}</span>
    </li>
  );
}

function SeatButton({ seat, business, chosen, onClick }: { seat: Seat; business: boolean; chosen: boolean; onClick: () => void }) {
  const name = [
    `Seat ${seat.number}`,
    POSITION_NAMES[seat.position].toLowerCase(),
    seat.kind !== "STANDARD" && KINDS[seat.kind].name.toLowerCase(),
    seat.taken ? "taken" : seat.fee > 0 && `${rupees(seat.fee)} extra`,
  ].filter(Boolean).join(", ");
  return (
    <button
      type="button"
      onClick={onClick}
      disabled={seat.taken}
      aria-pressed={chosen}
      aria-label={name}
      title={name}
      style={picture(business, chosen ? "chosen" : seat.taken ? "taken" : KINDS[seat.kind].picture)}
      className={`relative cursor-pointer focus-visible:z-10 bg-size-[100%_100%] transition hover:brightness-115 disabled:cursor-not-allowed disabled:hover:brightness-100 ${business ? "aspect-3/5" : "aspect-14/25"}`}
    >
      {/* The seat letter is on the cloth of the headrest */}
      <span className={`absolute inset-x-0 -translate-y-1/2 text-xs font-bold leading-none text-ink sm:text-sm sm:leading-none ${business ? "top-[86.5%]" : "top-[82.5%]"}`}>
        {seat.taken ? "×" : chosen ? "✓" : seat.letter}
      </span>
    </button>
  );
}
