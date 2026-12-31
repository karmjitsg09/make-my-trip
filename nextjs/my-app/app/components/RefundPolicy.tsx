// The same rules as models/RefundRule.java in the backend. The backend works out the real refund.
const RULES = [
  { when: "The airline cancels the flight", percent: 100, only: "FLIGHT" },
  { when: "You cancel within 24 hours of booking", percent: 50 },
  { when: "You cancel later, 3 days or more before the trip", percent: 25 },
  { when: "You cancel later than that", percent: 0 },
];

// Shown before booking, so nobody is surprised by the refund.
export default function RefundPolicy({ type }: { type: "FLIGHT" | "HOTEL" }) {
  return (
    <section className="card p-5">
      <h2 className="text-xl font-bold">If you cancel</h2>
      <dl className="mt-2 divide-y divide-line">
        {RULES.filter((rule) => !rule.only || rule.only === type).map((rule) => (
          <div key={rule.when} className="flex items-baseline justify-between gap-4 py-2.5">
            <dt>{rule.when}</dt>
            <dd className="shrink-0 font-bold">{rule.percent ? `${rule.percent}% back` : "No refund"}</dd>
          </div>
        ))}
      </dl>
      <p className="mt-1 text-sm text-muted">You see the exact amount before you confirm, and you can follow the refund in My trips.</p>
    </section>
  );
}
