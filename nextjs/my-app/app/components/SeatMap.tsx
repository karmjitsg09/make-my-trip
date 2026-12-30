"use client";

import { rupees } from "../lib/format";
import { POSITION_NAMES } from "../lib/seats";
import type { CabinSeats, Seat, SeatKind } from "../lib/types";

const KINDS: Record<SeatKind, { name: string; style: string }> = {
  STANDARD: { name: "Standard", style: "border-[#718785] bg-white" },
  PREFERRED: { name: "Preferred, near the front", style: "border-peacock bg-[#cfe5e4]" },
  EXTRA_LEGROOM: { name: "Extra legroom", style: "border-[#8a5a00] bg-marigold-soft" },
};
const TAKEN = "border-line bg-[#dde5e4] text-[#8fa09e]";

type Props = { cabin: CabinSeats; count: number; chosen: string[]; onChange: (seats: string[]) => void };

export default function SeatMap({ cabin, count, chosen, onChange }: Props) {
  const half = cabin.letters.length / 2;
  const rows = new Map<number, Seat[]>();
  for (const seat of cabin.seats) rows.set(seat.row, [...(rows.get(seat.row) ?? []), seat]);
  const kinds = (Object.keys(KINDS) as SeatKind[]).filter((kind) => cabin.seats.some((seat) => seat.kind === kind));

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
            <li key={kind} className="flex items-center gap-2">
              <span aria-hidden className={`size-5 rounded border-2 ${KINDS[kind].style}`} />
              {KINDS[kind].name}, {fee ? `+${rupees(fee)}` : "no extra cost"}
            </li>
          );
        })}
        <li className="flex items-center gap-2">
          <span aria-hidden className={`grid size-5 place-items-center rounded border-2 text-xs ${TAKEN}`}>×</span> Taken
        </li>
      </ul>

      <div role="group" aria-label="Seat map" className="mx-auto mt-4 max-h-112 w-fit max-w-full overflow-auto rounded-t-[4rem] border-2 border-line bg-mist px-1 pb-4 pt-8 sm:px-5">
        <p className="mb-3 text-center text-sm text-muted">Front of the plane</p>
        <div className="grid gap-1.5">
          {[...rows].map(([row, seats]) => (
            <div key={row} className="flex items-center justify-center gap-1">
              {cabin.letters.split("").map((letter, i) => {
                const seat = seats.find((s) => s.letter === letter);
                return (
                  <div key={letter} className="contents">
                    {i === half && <span className="w-6 text-center sm:w-7 text-sm text-muted">{row}</span>}
                    {seat ? <SeatButton seat={seat} chosen={chosen.includes(seat.number)} onClick={() => toggle(seat.number)} /> : <span className="size-9 sm:size-10" />}
                  </div>
                );
              })}
            </div>
          ))}
        </div>
      </div>
    </div>
  );
}

function SeatButton({ seat, chosen, onClick }: { seat: Seat; chosen: boolean; onClick: () => void }) {
  const name = [
    `Seat ${seat.number}`,
    POSITION_NAMES[seat.position].toLowerCase(),
    seat.kind !== "STANDARD" && KINDS[seat.kind].name.toLowerCase(),
    seat.taken ? "taken" : seat.fee > 0 && `${rupees(seat.fee)} extra`,
  ].filter(Boolean).join(", ");
  const style = chosen ? "border-peacock bg-peacock text-white" : seat.taken ? TAKEN : `${KINDS[seat.kind].style} hover:border-ink`;
  return (
    <button
      type="button"
      onClick={onClick}
      disabled={seat.taken}
      aria-pressed={chosen}
      aria-label={name}
      title={name}
      className={`size-9 shrink-0 sm:size-10 cursor-pointer rounded-t-lg rounded-b border-2 text-sm font-semibold disabled:cursor-not-allowed ${style}`}
    >
      {seat.taken ? "×" : chosen ? "✓" : seat.letter}
    </button>
  );
}
