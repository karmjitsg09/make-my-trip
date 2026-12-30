"use client";

import { useState } from "react";
import { plural } from "../lib/format";
import { useApi } from "../lib/hooks";
import type { Page, Review, ReviewSummary, ReviewType } from "../lib/types";
import { SelectField } from "./Field";
import { Empty, ErrorBox, Loading } from "./Messages";
import Pager from "./Pager";
import ReviewCard from "./ReviewCard";

// The average, how many of each star, and the reviews themselves.
export default function Reviews({ type, target }: { type: ReviewType; target: string }) {
  const [filters, setFilters] = useState({ sort: "helpful", stars: "", withPhotos: false, page: 0 });
  const query = new URLSearchParams({ type, target, sort: filters.sort, page: String(filters.page), size: "5" });
  if (filters.stars) query.set("stars", filters.stars);
  if (filters.withPhotos) query.set("withPhotos", "true");

  const summaries = useApi<ReviewSummary[]>(`/reviews/summaries?${new URLSearchParams({ type, targets: target })}`);
  const { data, error, reload, setData } = useApi<Page<Review>>(`/reviews?${query}`);
  const summary = summaries.data?.[0];

  if (summaries.data && !summary) {
    return (
      <Empty title="No reviews yet">
        Travellers can write one from My trips after they travel.
      </Empty>
    );
  }

  return (
    <div className="grid items-start gap-6 lg:grid-cols-[18rem_1fr]">
      <div className="card grid gap-5 p-5">
        {summary && (
          <div>
            <p>
              <strong className="text-4xl tabular-nums">{summary.average.toFixed(1)}</strong> out of 5
            </p>
            <p className="text-sm text-muted">
              {plural(summary.count, "review")}
              {summary.demoCount > 0 && `, ${summary.demoCount} of them made up for this demo`}
            </p>
            <ul className="mt-3 grid gap-1.5 text-sm">
              {[5, 4, 3, 2, 1].map((n) => {
                const count = summary.stars[n - 1];
                return (
                  <li key={n} className="grid grid-cols-[3.5rem_1fr_2rem] items-center gap-2">
                    <span>{plural(n, "star")}</span>
                    <span aria-hidden className="h-2 overflow-hidden rounded-full bg-mist">
                      <span className="block h-full bg-peacock" style={{ width: `${(count / summary.count) * 100}%` }} />
                    </span>
                    <span className="text-right tabular-nums">{count}</span>
                  </li>
                );
              })}
            </ul>
          </div>
        )}
        <SelectField label="Sort by" value={filters.sort} onChange={(e) => setFilters({ ...filters, sort: e.target.value, page: 0 })}>
          <option value="helpful">Most helpful</option>
          <option value="newest">Newest</option>
          <option value="highest">Highest rated</option>
        </SelectField>
        <SelectField label="Show" value={filters.stars} onChange={(e) => setFilters({ ...filters, stars: e.target.value, page: 0 })}>
          <option value="">All ratings</option>
          {[5, 4, 3, 2, 1].map((n) => (
            <option key={n} value={n}>Only {plural(n, "star")}</option>
          ))}
        </SelectField>
        <label className="flex min-h-11 cursor-pointer items-center gap-3">
          <input
            type="checkbox"
            className="size-5 accent-peacock"
            checked={filters.withPhotos}
            onChange={(e) => setFilters({ ...filters, withPhotos: e.target.checked, page: 0 })}
          />
          Only with photos
        </label>
      </div>
      <div className="min-w-0">
        {error && <ErrorBox error={error} onRetry={reload} />}
        {!error && !data && <Loading text="Loading reviews…" />}
        {data && data.items.length === 0 && <Empty title="No reviews match">Try showing all ratings.</Empty>}
        {data && data.items.length > 0 && (
          <ul className="grid gap-4">
            {data.items.map((review) => (
              <ReviewCard
                key={review.id}
                review={review}
                onChange={(changed) => setData({ ...data, items: data.items.map((r) => (r.id === changed.id ? changed : r)) })}
              />
            ))}
          </ul>
        )}
        {data && <Pager page={data} onChange={(page) => setFilters({ ...filters, page })} />}
      </div>
    </div>
  );
}
