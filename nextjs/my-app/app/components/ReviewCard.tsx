"use client";

import { useRouter } from "next/navigation";
import { useRef, useState } from "react";
import { api, ApiError, toApiError } from "../lib/api";
import { day, FLAG_REASONS, plural } from "../lib/format";
import { useSession } from "../lib/session";
import type { Review } from "../lib/types";
import { SelectField, TextAreaField } from "./Field";
import { FormError } from "./Messages";
import { RatingStars } from "./Rating";
import ReviewPhotos from "./ReviewPhotos";

export default function ReviewCard({ review, onChange }: { review: Review; onChange: (review: Review) => void }) {
  const { session } = useSession();
  const router = useRouter();
  const [open, setOpen] = useState<"reply" | "report" | null>(null);
  const [text, setText] = useState("");
  const [reason, setReason] = useState("");
  const [error, setError] = useState<ApiError | null>(null);
  const [sending, setSending] = useState(false);
  const locked = useRef(false); // stops a fast double click

  // Visitors go to the login page first and then come back here.
  function loggedIn() {
    if (session) return true;
    router.push(`/login?next=${encodeURIComponent(window.location.pathname + window.location.search)}`);
    return false;
  }

  async function send(path: string, method: string, body?: unknown) {
    if (locked.current) return;
    locked.current = true;
    setSending(true);
    setError(null);
    try {
      onChange(await api<Review>(`/reviews/${review.id}/${path}`, method, body));
      setOpen(null);
      setText("");
    } catch (e) {
      setError(toApiError(e));
    } finally {
      locked.current = false;
      setSending(false);
    }
  }

  function toggle(panel: "reply" | "report") {
    if (!loggedIn()) return;
    setError(null);
    setOpen(open === panel ? null : panel);
  }

  return (
    <li className="card p-5">
      <div className="flex flex-wrap items-center gap-x-3 gap-y-1">
        <RatingStars rating={review.rating} />
        <p className="font-semibold">{review.mine ? "You" : review.authorName}</p>
        <p className="text-sm text-muted">{day(review.createdAt)}</p>
        {review.demo && <span className="rounded-full bg-marigold-soft px-3 py-0.5 text-sm font-semibold text-[#6b4700]">Demo review</span>}
      </div>
      {/* React shows this as plain text, so a script typed here never runs. */}
      <p className="mt-3 max-w-prose whitespace-pre-line break-words">{review.text}</p>
      <ReviewPhotos review={review} />

      <div className="mt-4 flex flex-wrap items-center gap-2">
        {review.mine ? (
          <p className="text-sm text-muted">{plural(review.helpfulCount, "person", "people")} found this helpful</p>
        ) : (
          <button
            type="button"
            aria-pressed={review.helpfulByMe}
            disabled={sending}
            onClick={() => loggedIn() && send("helpful", review.helpfulByMe ? "DELETE" : "POST")}
            className={`btn btn-plain ${review.helpfulByMe ? "border-peacock bg-good-soft" : ""}`}
          >
            Helpful ({review.helpfulCount})
          </button>
        )}
        <button type="button" aria-expanded={open === "reply"} onClick={() => toggle("reply")} className="btn btn-plain">
          Reply
        </button>
        {!review.mine &&
          (review.reportedByMe ? (
            <p className="px-2 text-sm text-muted">You reported this</p>
          ) : (
            <button type="button" aria-expanded={open === "report"} onClick={() => toggle("report")} className="btn btn-plain">
              Report
            </button>
          ))}
      </div>
      {!open && error && <div className="mt-3"><FormError error={error} /></div>}

      {open === "reply" && (
        <form
          noValidate
          className="mt-4 grid max-w-xl gap-3"
          onSubmit={(e) => {
            e.preventDefault();
            send("replies", "POST", { text });
          }}
        >
          <TextAreaField label="Your reply" name="text" value={text} maxLength={500} error={error} onChange={(e) => setText(e.target.value)} />
          <FormError error={error} />
          <button className="btn justify-self-start" disabled={sending}>{sending ? "Sending…" : "Send reply"}</button>
        </form>
      )}
      {open === "report" && (
        <form
          noValidate
          className="mt-4 grid max-w-xl gap-3"
          onSubmit={(e) => {
            e.preventDefault();
            send("flag", "POST", { reason: reason || null });
          }}
        >
          <SelectField label="What is wrong with it?" name="reason" value={reason} error={error} onChange={(e) => setReason(e.target.value)}>
            <option value="">Choose a reason</option>
            {Object.entries(FLAG_REASONS).map(([value, label]) => (
              <option key={value} value={value}>{label}</option>
            ))}
          </SelectField>
          <FormError error={error} />
          <button className="btn justify-self-start" disabled={sending}>{sending ? "Sending…" : "Send report"}</button>
        </form>
      )}

      {review.replies.length > 0 && (
        <ul className="mt-4 grid gap-3 border-l-2 border-line pl-4" aria-label="Replies">
          {review.replies.map((reply) => (
            <li key={reply.replyId}>
              <p className="text-sm">
                <strong>{reply.authorName}</strong> <span className="text-muted">{day(reply.createdAt)}</span>
              </p>
              <p className="max-w-prose whitespace-pre-line break-words">{reply.text}</p>
            </li>
          ))}
        </ul>
      )}
    </li>
  );
}
