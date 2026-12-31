import type { Booking, BookingStatus, CabinType, CancelReason, FlagReason, FlightStatus, Refund } from "./types";

const INDIA = "Asia/Kolkata";

export function rupees(amount: number): string {
  return new Intl.NumberFormat("en-IN", {
    style: "currency",
    currency: "INR",
    minimumFractionDigits: Number.isInteger(amount) ? 0 : 2,
    maximumFractionDigits: 2,
  }).format(amount);
}

export function time(iso: string): string {
  return new Intl.DateTimeFormat("en-GB", { timeZone: INDIA, hour: "2-digit", minute: "2-digit" }).format(new Date(iso));
}

// Works for a full time ("2027-01-05T06:00:00Z") and for a plain day ("2027-01-05").
export function day(iso: string): string {
  const date = new Date(iso.length === 10 ? `${iso}T12:00:00+05:30` : iso);
  return new Intl.DateTimeFormat("en-GB", {
    timeZone: INDIA,
    weekday: "short",
    day: "numeric",
    month: "short",
    year: "numeric",
  }).format(date);
}

// "Thu 7 Jan", for narrow places
export function shortDay(isoDay: string): string {
  return new Intl.DateTimeFormat("en-GB", { timeZone: "UTC", weekday: "short", day: "numeric", month: "short" })
    .format(new Date(`${isoDay}T00:00:00Z`)).replace(",", "");
}

export function duration(minutes: number): string {
  const hours = Math.floor(minutes / 60);
  return `${hours ? `${hours}h ` : ""}${minutes % 60}m`;
}

export function todayInIndia(): string {
  return new Intl.DateTimeFormat("en-CA", { timeZone: INDIA }).format(new Date());
}

export function addDays(isoDay: string, days: number): string {
  if (!isoDay) return "";
  const date = new Date(`${isoDay}T00:00:00Z`);
  if (Number.isNaN(date.getTime())) return "";
  date.setUTCDate(date.getUTCDate() + days);
  return date.toISOString().slice(0, 10);
}

export function nightsBetween(checkIn: string, checkOut: string): number {
  return Math.round((Date.parse(checkOut) - Date.parse(checkIn)) / 86400000);
}

// For <input type="datetime-local">, which has no time zone. We always mean India time.
export function toIndiaInput(iso: string): string {
  return new Intl.DateTimeFormat("sv-SE", { timeZone: INDIA, dateStyle: "short", timeStyle: "short" })
    .format(new Date(iso))
    .replace(" ", "T");
}

export function fromIndiaInput(value: string): string | null {
  return value ? new Date(`${value}:00+05:30`).toISOString() : null;
}

export const CABIN_NAMES: Record<CabinType, string> = {
  ECONOMY: "Economy",
  PREMIUM_ECONOMY: "Premium economy",
  BUSINESS: "Business",
};

export const STATUS_STYLES: Record<FlightStatus, string> = {
  SCHEDULED: "bg-good-soft text-good",
  DELAYED: "bg-danger-soft text-danger",
  BOARDING: "bg-marigold-soft text-[#6b4700]",
  DEPARTED: "bg-mist text-peacock",
  LANDED: "bg-[#e8ecec] text-muted",
  CANCELLED: "bg-danger-soft text-danger",
};

export const CANCEL_REASONS: Record<CancelReason, string> = {
  CHANGE_OF_PLANS: "My plans changed",
  BOOKED_BY_MISTAKE: "I booked by mistake",
  WRONG_DATES: "I chose the wrong dates",
  FOUND_BETTER_PRICE: "I found a better price",
  ILLNESS_OR_EMERGENCY: "Illness or emergency",
  OTHER: "Another reason",
};

export const FLAG_REASONS: Record<FlagReason, string> = {
  SPAM: "It is an advert or spam",
  RUDE: "It is rude or hateful",
  NOT_TRUE: "It is not true",
  PRIVATE_DETAILS: "It shows private details",
  OTHER: "Something else",
};

// Only for showing the Review button in lists. The backend decides for certain.
export function tripEnded(booking: Booking, nowSeconds: number): boolean {
  const end = booking.type === "FLIGHT" ? booking.arrivalTime! : `${booking.checkOut}T00:00:00+05:30`;
  return nowSeconds > 0 && Date.parse(end) / 1000 <= nowSeconds;
}

// One short line for lists
export function refundLine(refund: Refund): string {
  if (refund.status === "NONE") return "No refund";
  return `Refund of ${rupees(refund.amount)}: ${refund.status.toLowerCase()}`;
}

// The backend decides for certain. This only hides the Cancel button when it cannot work.
export function canCancel(booking: Booking, status: BookingStatus, nowSeconds: number): boolean {
  const start = booking.type === "FLIGHT" ? booking.departureTime! : `${booking.checkIn}T14:00:00+05:30`;
  return (status === "PENDING" || status === "CONFIRMED") && Date.parse(start) / 1000 > nowSeconds;
}

export function plural(count: number, word: string, many = `${word}s`): string {
  return `${count} ${count === 1 ? word : many}`;
}

// The backend marks unpaid bookings as expired every 30 seconds. This shows it straight away.
export function shownStatus(booking: Booking, nowSeconds: number): BookingStatus {
  const holdEnded = nowSeconds > 0 && Date.parse(booking.holdExpiresAt) / 1000 <= nowSeconds;
  return booking.status === "PENDING" && holdEnded ? "EXPIRED" : booking.status;
}
