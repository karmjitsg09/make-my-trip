import Link from "next/link";
import { plural } from "../lib/format";
import type { ReviewSummary } from "../lib/types";

export function RatingStars({ rating }: { rating: number }) {
  return (
    <span role="img" aria-label={`${rating} out of 5 stars`} className="tracking-wide text-[#8a5a00]">
      {"★".repeat(rating)}
      <span className="text-[#a9b8b6]">{"★".repeat(5 - rating)}</span>
    </span>
  );
}

// The travellers' score. It is a number in a box, so it is not mixed up with a hotel's own stars.
export function RatingLink({ summary, href }: { summary?: ReviewSummary; href: string }) {
  if (!summary) return null;
  return (
    <Link href={href} className="inline-flex min-h-8 items-center gap-2 text-sm text-peacock">
      <span className="rounded-md bg-peacock px-2 py-0.5 font-bold text-white tabular-nums">{summary.average.toFixed(1)}</span>
      <span className="underline underline-offset-4">
        <span className="sr-only">out of 5 from </span>
        {plural(summary.count, "review")}
      </span>
    </Link>
  );
}

const WORDS = ["", "Bad", "Poor", "Fine", "Good", "Excellent"];

export function StarPicker({ value, onChange, message }: { value: number; onChange: (value: number) => void; message?: string }) {
  return (
    <fieldset aria-describedby={message ? "rating-help" : undefined}>
      <legend className="mb-1 text-sm font-semibold">Your rating</legend>
      <div className="flex flex-wrap items-center gap-x-1">
        {[1, 2, 3, 4, 5].map((n) => (
          <label
            key={n}
            className="cursor-pointer rounded-md px-1 text-4xl leading-none has-[:focus-visible]:outline-3 has-[:focus-visible]:outline-marigold"
          >
            <input
              type="radio"
              name="rating"
              value={n}
              checked={value === n}
              onChange={() => onChange(n)}
              className="sr-only"
              aria-label={`${plural(n, "star")}, ${WORDS[n]}`}
            />
            <span aria-hidden className={n <= value ? "text-[#8a5a00]" : "text-[#a9b8b6]"}>★</span>
          </label>
        ))}
        <span className="ml-2 font-semibold">{WORDS[value]}</span>
      </div>
      {message && <p id="rating-help" className="mt-1 text-sm font-semibold text-danger">{message}</p>}
    </fieldset>
  );
}
