import { day, rupees, time } from "../lib/format";
import type { Booking } from "../lib/types";

const ORDER = ["PENDING", "PROCESSED", "COMPLETED"];

// Pending, Processed, Completed: each step shows when it happened.
export default function RefundTracker({ booking }: { booking: Booking }) {
  const refund = booking.refund;
  if (!refund) return null;
  const at = (iso: string | null) => (iso ? `${day(iso)}, ${time(iso)}` : null);
  if (refund.status === "NONE") {
    return (
      <section className="card mt-5 p-5">
        <h2 className="text-lg font-bold">No refund</h2>
        <p className="mt-1">{refund.ruleText}.</p>
      </section>
    );
  }
  const reached = ORDER.indexOf(refund.status);
  const steps = [
    { name: "Pending", text: "We have your refund request", when: at(booking.cancelledAt) },
    { name: "Processed", text: "Sent to your bank", when: at(refund.processedAt) },
    { name: "Completed", text: "Should now be in your account", when: at(refund.completedAt) },
  ];
  return (
    <section className="card mt-5 p-5" aria-label="Refund">
      <h2 className="text-lg font-bold">Refund of {rupees(refund.amount)}</h2>
      <p className="mt-1">
        {refund.percent}% of {rupees(booking.totalAmount)}. {refund.ruleText}.
      </p>
      <ol className="mt-5">
        {steps.map((step, i) => {
          const done = i <= reached;
          return (
            <li key={step.name} aria-current={i === reached ? "step" : undefined} className="relative flex gap-4 pb-6 last:pb-0">
              {i < steps.length - 1 && (
                <span aria-hidden className={`absolute left-[9px] top-6 bottom-0 w-0.5 ${i < reached ? "bg-peacock" : "bg-line"}`} />
              )}
              <span aria-hidden className={`mt-1 size-5 shrink-0 rounded-full border-2 ${done ? "border-peacock bg-peacock" : "border-line bg-white"}`} />
              <div className={done ? "" : "text-muted"}>
                <p className="font-semibold">
                  {step.name}
                  {!done && <span className="font-normal"> (not yet)</span>}
                </p>
                {done && <p>{step.text}</p>}
                {done && step.when && <p className="text-sm text-muted">{step.when}</p>}
              </div>
            </li>
          );
        })}
      </ol>
      {refund.status !== "COMPLETED" && refund.expectedBy && (
        <p className="mt-4">
          Expected by {day(refund.expectedBy)}
          {booking.paymentMode === "DEMO" && `, ${time(refund.expectedBy)}`}.
        </p>
      )}
      <p className="mt-2 text-sm text-muted">
        {booking.paymentMode === "DEMO"
          ? "This is a demo refund, so no real money moves and the steps take minutes. A real refund takes 5 to 7 working days."
          : "Banks usually take 5 to 7 working days."}
      </p>
    </section>
  );
}
