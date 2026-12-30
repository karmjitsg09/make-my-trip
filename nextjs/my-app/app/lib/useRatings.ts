import { useApi } from "./hooks";
import type { ReviewSummary, ReviewType } from "./types";

// Loads the ratings of everything on the page in one request.
export function useRatings(type: ReviewType, ids: string[]) {
  const query = new URLSearchParams({ type, targets: [...new Set(ids)].join(",") });
  const { data } = useApi<ReviewSummary[]>(ids.length ? `/reviews/summaries?${query}` : null);
  return (id: string) => data?.find((summary) => summary.targetId === id);
}
