"use client";

import { useState } from "react";
import { Empty, ErrorBox, Loading } from "../../components/Messages";
import Pager from "../../components/Pager";
import { RatingStars } from "../../components/Rating";
import ReviewPhotos from "../../components/ReviewPhotos";
import { api, ApiError, toApiError } from "../../lib/api";
import { day, FLAG_REASONS, plural } from "../../lib/format";
import { useApi } from "../../lib/hooks";
import type { FlaggedReview, Page } from "../../lib/types";

export default function AdminReviews() {
  const [pageNumber, setPageNumber] = useState(0);
  const { data, error, reload } = useApi<Page<FlaggedReview>>(`/admin/reviews/flagged?page=${pageNumber}`);
  const [problem, setProblem] = useState<ApiError | null>(null);
  const [busy, setBusy] = useState(false);

  async function act(path: string, method: string, body?: unknown) {
    setBusy(true);
    setProblem(null);
    try {
      await api(`/admin/reviews/${path}`, method, body);
      // The last one on this page may be gone now.
      if (data?.items.length === 1 && pageNumber > 0) setPageNumber(pageNumber - 1);
      else reload();
    } catch (e) {
      setProblem(toApiError(e));
    } finally {
      setBusy(false);
    }
  }

  return (
    <>
      <h1 className="text-3xl font-bold">Reported reviews</h1>
      <p className="mb-5 mt-1 text-muted">Keep a review if it is fine. Removing it hides it from everyone and from the rating.</p>
      {problem && <div className="mb-4"><ErrorBox error={problem} /></div>}
      {error && <ErrorBox error={error} onRetry={reload} />}
      {!error && !data && <Loading text="Loading reports…" />}
      {data && data.items.length === 0 && <Empty title="Nothing to check">New reports show up here.</Empty>}
      {data && (
        <ul className="grid gap-4">
          {data.items.map(({ review, reasons }) => (
            <li key={review.id} className="card p-5">
              <p className="text-sm text-muted">
                {review.targetName} · {review.authorName} · {day(review.createdAt)}
              </p>
              <p className="mt-1 font-semibold text-danger">
                {plural(reasons.length, "report")}: {[...new Set(reasons)].map((r) => FLAG_REASONS[r]).join(", ")}
              </p>
              <div className="mt-3"><RatingStars rating={review.rating} /></div>
              <p className="mt-1 max-w-prose whitespace-pre-line break-words">{review.text}</p>
              <ReviewPhotos review={review} />
              {review.replies.length > 0 && (
                <ul className="mt-4 grid gap-3 border-l-2 border-line pl-4" aria-label="Replies">
                  {review.replies.map((reply) => (
                    <li key={reply.replyId}>
                      <p className="max-w-prose break-words"><strong>{reply.authorName}:</strong> {reply.text}</p>
                      <button
                        type="button"
                        disabled={busy}
                        className="link min-h-8 text-sm"
                        aria-label={`Remove the reply from ${reply.authorName}`}
                        onClick={() => act(`${review.id}/replies/${reply.replyId}`, "DELETE")}
                      >
                        Remove reply
                      </button>
                    </li>
                  ))}
                </ul>
              )}
              <div className="mt-4 flex flex-wrap gap-3">
                <button type="button" disabled={busy} className="btn btn-plain" onClick={() => act(`${review.id}/moderation`, "POST", { action: "KEEP" })}>
                  Keep review
                </button>
                <button type="button" disabled={busy} className="btn btn-danger" onClick={() => act(`${review.id}/moderation`, "POST", { action: "REMOVE" })}>
                  Remove review
                </button>
              </div>
            </li>
          ))}
        </ul>
      )}
      {data && <Pager page={data} onChange={setPageNumber} />}
    </>
  );
}
