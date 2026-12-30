"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { BookingSummary, PriceTable, StatusBadge } from "../../components/BookingParts";
import FlightStatusCard from "../../components/FlightStatusCard";
import { ErrorBox, Loading } from "../../components/Messages";
import PriceGraph from "../../components/PriceGraph";
import RefundTracker from "../../components/RefundTracker";
import { api } from "../../lib/api";
import { canCancel, CANCEL_REASONS, day, shownStatus, time } from "../../lib/format";
import { useApi, useNow } from "../../lib/hooks";
import type { Booking, BookingReview, FlightStatusInfo } from "../../lib/types";

const HEADINGS = {
  PENDING: "Your booking is waiting for payment",
  CONFIRMED: "Your booking is confirmed",
  COMPLETED: "This trip is complete",
  CANCELLED: "This booking was cancelled",
  EXPIRED: "This booking expired",
};

export default function BookingDetails({ id }: { id: string }) {
  const now = useNow();
  const path = `/bookings/${encodeURIComponent(id)}`;
  const { data: booking, error, reload, setData } = useApi<Booking>(path);
  const paid = booking?.status === "CONFIRMED" || booking?.status === "COMPLETED";
  const { data: review } = useApi<BookingReview>(paid ? `${path}/review` : null);

  const [showPrices, setShowPrices] = useState(false);
  const { data: live } = useApi<FlightStatusInfo>(paid && booking.flightId ? `/flights/${booking.flightId}/status` : null, 15000);

  // While a refund is on its way, look for news every 15 seconds without reloading the page.
  const refundMoving = booking?.refund?.status === "PENDING" || booking?.refund?.status === "PROCESSED";
  useEffect(() => {
    if (!refundMoving) return;
    const timer = setInterval(() => api<Booking>(path).then(setData).catch(() => {}), 15000);
    return () => clearInterval(timer);
  }, [refundMoving, path, setData]);

  if (error) return <div className="page"><ErrorBox error={error} onRetry={reload} /></div>;
  if (!booking || !now) return <div className="page"><Loading text="Loading your booking…" /></div>;
  const status = shownStatus(booking, now);
  const historyPath = booking.type === "FLIGHT"
    ? `/flights/${booking.flightId}/price-history?cabin=${booking.cabinType}`
    : `/hotels/${booking.hotelId}/price-history?${new URLSearchParams({ room: booking.roomTypeName!, date: booking.checkIn! })}`;

  return (
    <div className="page max-w-2xl">
      <h1 className="text-3xl font-bold">{HEADINGS[status]}</h1>
      <div className="card mt-5">
        <div className="p-5">
          <div className="mb-4 flex flex-wrap items-center justify-between gap-2">
            <p className="font-semibold">{booking.reference}</p>
            <StatusBadge status={status} />
          </div>
          <BookingSummary booking={booking} />
          <h2 className="mt-5 font-bold">{booking.type === "FLIGHT" ? "Travellers" : "Guests"}</h2>
          <ul>
            {booking.travellers.map((person, i) => (
              <li key={i} className="break-words">
                {[person.firstName, person.lastName].filter(Boolean).join(" ")}, age {person.age}
              </li>
            ))}
          </ul>
        </div>
        <div className="stub p-5">
          <PriceTable booking={booking} />
          {booking.paidAt && (
            <p className="mt-4 text-sm text-muted">
              Paid on {day(booking.paidAt)} at {time(booking.paidAt)}
              {booking.paymentMode === "DEMO" ? " with a demo payment" : " with a Razorpay test payment"}.
            </p>
          )}
          {booking.cancelledAt && booking.cancelReason && (
            <p className="mt-2 text-sm text-muted">
              Cancelled on {day(booking.cancelledAt)} at {time(booking.cancelledAt)}. Reason: {CANCEL_REASONS[booking.cancelReason]}.
            </p>
          )}
        </div>
      </div>
      <RefundTracker booking={booking} />
      {live && status === "CONFIRMED" && (
        <section className="mt-8">
          <h2 className="mb-3 text-2xl font-bold">Live flight status</h2>
          <FlightStatusCard flight={live} />
        </section>
      )}
      <details className="card mt-5 p-5" onToggle={(event) => setShowPrices(event.currentTarget.open)}>
        <summary className="link cursor-pointer">
          See how the price {booking.type === "HOTEL" && "of the first night "}changed
        </summary>
        {showPrices && <div className="mt-4"><PriceGraph path={historyPath} /></div>}
      </details>
      <div className="mt-5 flex flex-wrap gap-3">
        {status === "PENDING" && (
          <Link href={`/pay/${booking.id}`} className="btn btn-accent">
            Pay now
          </Link>
        )}
        <Link href="/trips" className="btn btn-plain">
          My trips
        </Link>
        {review && (review.canReview || review.review) && (
          <Link href={`/bookings/${booking.id}/review`} className="btn btn-plain">
            {review.review ? "Your review" : "Write a review"}
          </Link>
        )}
        {canCancel(booking, status, now) && (
          <Link href={`/bookings/${booking.id}/cancel`} className="btn btn-plain text-danger">
            Cancel booking
          </Link>
        )}
      </div>
    </div>
  );
}
