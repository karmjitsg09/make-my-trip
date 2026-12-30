"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useRef, useState } from "react";
import { BookingSummary } from "../../../components/BookingParts";
import { SelectField } from "../../../components/Field";
import { ErrorBox, FormError, Loading } from "../../../components/Messages";
import { api, ApiError, toApiError } from "../../../lib/api";
import { CANCEL_REASONS, day, rupees } from "../../../lib/format";
import { useApi } from "../../../lib/hooks";
import type { Booking, CancellationPreview } from "../../../lib/types";

export default function CancelBooking({ id }: { id: string }) {
  const path = `/bookings/${encodeURIComponent(id)}`;
  const router = useRouter();
  const { data: booking, error: bookingError, reload: reloadBooking } = useApi<Booking>(path);
  const { data: preview, error: previewError, reload: reloadPreview } = useApi<CancellationPreview>(`${path}/cancellation`);
  const [reason, setReason] = useState("");
  const [error, setError] = useState<ApiError | null>(null);
  const [sending, setSending] = useState(false);
  const locked = useRef(false); // stops a fast double click

  async function cancel(event: React.FormEvent) {
    event.preventDefault();
    if (!preview || locked.current) return;
    if (!reason) {
      setError(new ApiError("Choose a reason", 400, { reason: "Choose a reason" }));
      return;
    }
    locked.current = true;
    setSending(true);
    setError(null);
    try {
      // We send back the amount we showed. The backend refuses if its own amount is different by now.
      await api(`${path}/cancel`, "POST", { reason, refundAmount: preview.refundAmount });
      router.replace(`/bookings/${id}`);
    } catch (e) {
      const problem = toApiError(e);
      setError(problem);
      if (problem.status === 409) reloadPreview();
      locked.current = false;
      setSending(false);
    }
  }

  const loadError = bookingError || previewError;
  if (loadError) {
    return (
      <div className="page max-w-2xl">
        <h1 className="mb-5 text-3xl font-bold">Cancel booking</h1>
        <ErrorBox error={loadError} onRetry={() => { reloadBooking(); reloadPreview(); }} />
        <Link href={`/bookings/${id}`} className="btn btn-plain mt-4">Back to the booking</Link>
      </div>
    );
  }
  if (!booking) return <div className="page"><Loading text="Loading your booking…" /></div>;

  return (
    <div className="page max-w-2xl">
      <h1 className="text-3xl font-bold">Cancel booking</h1>
      <div className="card mt-5">
        <div className="p-5">
          <p className="mb-3 text-sm text-muted">{booking.reference}</p>
          <BookingSummary booking={booking} />
        </div>
        <div className="stub p-5" aria-live="polite">
          {!preview ? (
            <Loading text="Working out your refund…" />
          ) : (
            <>
              <dl className="grid grid-cols-[1fr_auto] items-baseline gap-y-2 tabular-nums">
                <dt>You paid</dt>
                <dd className="text-right">{rupees(preview.paidAmount)}</dd>
                <dt className="text-lg font-bold">You get back</dt>
                <dd className="text-right text-lg font-bold">{rupees(preview.refundAmount)}</dd>
              </dl>
              {preview.expectedBy && booking.paymentMode !== "DEMO" && (
                <p className="mt-2 text-sm text-muted">Expected in your account by {day(preview.expectedBy)}.</p>
              )}
              {preview.expectedBy && booking.paymentMode === "DEMO" && (
                <p className="mt-2 text-sm text-muted">This was a demo payment, so no real money moves.</p>
              )}
              <table className="mt-5 w-full text-left">
                <caption className="mb-2 text-left font-bold">How refunds work</caption>
                <thead>
                  <tr className="text-sm text-muted">
                    <th className="pb-1 font-normal">When</th>
                    <th className="pb-1 text-right font-normal">Refund</th>
                  </tr>
                </thead>
                <tbody>
                  {preview.rules.map((rule) => {
                    const applies = rule.rule === preview.rule;
                    return (
                      <tr key={rule.rule} className={`border-t border-line ${applies ? "bg-marigold-soft font-semibold" : ""}`}>
                        <td className="px-2 py-2">
                          {rule.text}
                          {applies && <span className="block text-sm">This applies to you</span>}
                        </td>
                        <td className="px-2 py-2 text-right tabular-nums">{rule.percent}%</td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </>
          )}
        </div>
      </div>
      <form onSubmit={cancel} noValidate className="card mt-5 grid gap-4 p-5">
        <SelectField label="Why are you cancelling?" name="reason" value={reason} error={error} onChange={(e) => setReason(e.target.value)}>
          <option value="">Choose a reason</option>
          {Object.entries(CANCEL_REASONS).map(([value, label]) => (
            <option key={value} value={value}>{label}</option>
          ))}
        </SelectField>
        <FormError error={error} />
        <div className="flex flex-wrap gap-3">
          <button className="btn btn-danger" disabled={!preview || sending}>
            {sending ? "Cancelling…" : "Cancel this booking"}
          </button>
          <Link href={`/bookings/${id}`} className="btn btn-plain">Keep my booking</Link>
        </div>
      </form>
    </div>
  );
}
