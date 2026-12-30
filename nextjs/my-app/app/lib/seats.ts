import type { Seat, SeatPosition } from "./types";

export const POSITION_NAMES: Record<SeatPosition, string> = { WINDOW: "Window", MIDDLE: "Middle", AISLE: "Aisle" };

// Finds free seats without an extra fee in the position the user likes.
// Gives an empty list when there are not enough, so the user chooses.
export function usualSeats(seats: Seat[], count: number, position: SeatPosition | null): string[] {
  if (!position) return [];
  const good = seats.filter((seat) => !seat.taken && seat.fee === 0 && seat.position === position);
  return good.length < count ? [] : good.slice(0, count).map((seat) => seat.number);
}
