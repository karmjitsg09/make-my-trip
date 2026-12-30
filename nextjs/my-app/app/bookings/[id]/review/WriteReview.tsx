"use client";

import Link from "next/link";
import { useEffect, useRef, useState } from "react";
import { BookingSummary } from "../../../components/BookingParts";
import { TextAreaField } from "../../../components/Field";
import { Empty, ErrorBox, FormError, Loading } from "../../../components/Messages";
import { RatingStars, StarPicker } from "../../../components/Rating";
import ReviewPhotos from "../../../components/ReviewPhotos";
import { api, ApiError, toApiError } from "../../../lib/api";
import { useApi } from "../../../lib/hooks";
import { shrinkPhoto } from "../../../lib/photos";
import type { Booking, BookingReview, Review } from "../../../lib/types";

const MAX_PHOTOS = 4;
type Photo = { file: File; preview: string };

export default function WriteReview({ id }: { id: string }) {
  const path = `/bookings/${encodeURIComponent(id)}`;
  const { data: booking, error: bookingError, reload: reloadBooking } = useApi<Booking>(path);
  const { data: state, error: stateError, reload, setData } = useApi<BookingReview>(`${path}/review`);
  const [rating, setRating] = useState(0);
  const [text, setText] = useState("");
  const [photos, setPhotos] = useState<Photo[]>([]);
  const [error, setError] = useState<ApiError | null>(null);
  const [photoError, setPhotoError] = useState("");
  const [busy, setBusy] = useState<"" | "photos" | "sending">("");
  const locked = useRef(false); // stops a fast double click
  const previews = useRef<string[]>([]);
  useEffect(() => () => previews.current.forEach((url) => URL.revokeObjectURL(url)), []);

  async function addPhotos(input: HTMLInputElement) {
    const chosen = [...(input.files ?? [])];
    input.value = ""; // so the same photo can be chosen again after removing it
    setPhotoError("");
    const room = MAX_PHOTOS - photos.length;
    if (chosen.length > room) setPhotoError(`You can add at most ${MAX_PHOTOS} photos.`);
    setBusy("photos");
    const ready: Photo[] = [];
    for (const file of chosen.slice(0, room)) {
      try {
        const small = await shrinkPhoto(file);
        const preview = URL.createObjectURL(small);
        previews.current.push(preview);
        ready.push({ file: small, preview });
      } catch (e) {
        setPhotoError((e as Error).message);
      }
    }
    setPhotos((now) => [...now, ...ready]);
    setBusy("");
  }

  async function send(event: React.FormEvent) {
    event.preventDefault();
    if (locked.current) return;
    locked.current = true;
    setBusy("sending");
    setError(null);
    const form = new FormData();
    if (rating) form.set("rating", String(rating));
    form.set("text", text);
    photos.forEach((photo) => form.append("photos", photo.file));
    try {
      const review = await api<Review>(`${path}/review`, "POST", form);
      setData({ canReview: false, message: null, review });
    } catch (e) {
      setError(toApiError(e));
    } finally {
      locked.current = false;
      setBusy("");
    }
  }

  const loadError = bookingError || stateError;
  if (loadError) {
    return <div className="page max-w-2xl"><ErrorBox error={loadError} onRetry={() => { reloadBooking(); reload(); }} /></div>;
  }
  if (!booking || !state) return <div className="page"><Loading text="Loading your booking…" /></div>;
  const review = state.review;

  return (
    <div className="page max-w-2xl">
      <h1 className="text-3xl font-bold">{review ? "Your review" : "Write a review"}</h1>
      <div className="card my-5 p-5">
        <BookingSummary booking={booking} />
      </div>

      {review && (
        <div className="card p-5">
          {review.removed && (
            <p className="mb-3 rounded-lg bg-danger-soft p-3 font-semibold text-danger">
              Our team removed this review, so other people cannot see it.
            </p>
          )}
          <RatingStars rating={review.rating} />
          <p className="mt-2 whitespace-pre-line break-words">{review.text}</p>
          {!review.removed && (
            <>
              <ReviewPhotos review={review} />
              <Link
                href={review.type === "HOTEL" ? `/hotels/${review.targetId}#reviews` : `/flights/reviews/${encodeURIComponent(review.targetId)}`}
                className="btn btn-plain mt-4"
              >
                See all reviews of {review.targetName}
              </Link>
            </>
          )}
        </div>
      )}

      {!review && !state.canReview && <Empty title={state.message ?? "This booking cannot be reviewed"} />}

      {!review && state.canReview && (
        <form onSubmit={send} noValidate className="card grid gap-5 p-5">
          <StarPicker value={rating} onChange={setRating} message={error?.fieldErrors.rating} />
          <TextAreaField
            label="Your review"
            name="text"
            rows={5}
            maxLength={2000}
            hint="At least 10 characters. Your first name and one letter are shown with it."
            value={text}
            error={error}
            onChange={(e) => setText(e.target.value)}
          />
          <div>
            <p className="mb-1 text-sm font-semibold">Photos (optional, up to {MAX_PHOTOS})</p>
            {photos.length > 0 && (
              <ul className="mb-3 flex flex-wrap gap-3">
                {photos.map((photo, i) => (
                  <li key={photo.preview} className="grid gap-1">
                    {/* eslint-disable-next-line @next/next/no-img-element -- a preview kept only in this browser */}
                    <img src={photo.preview} alt={`Your photo ${i + 1}`} className="size-24 rounded-lg border border-line object-cover" />
                    <button
                      type="button"
                      className="link min-h-8 text-sm"
                      aria-label={`Remove photo ${i + 1}`}
                      onClick={() => setPhotos(photos.filter((p) => p !== photo))}
                    >
                      Remove
                    </button>
                  </li>
                ))}
              </ul>
            )}
            {photos.length < MAX_PHOTOS && (
              <label className="btn btn-plain has-[:focus-visible]:outline-3 has-[:focus-visible]:outline-marigold">
                {busy === "photos" ? "Preparing…" : "Add photos"}
                <input
                  type="file"
                  accept="image/*"
                  multiple
                  className="sr-only"
                  disabled={busy !== ""}
                  onChange={(e) => addPhotos(e.target)}
                />
              </label>
            )}
            {(photoError || error?.fieldErrors.photos) && (
              <p role="alert" className="mt-2 text-sm font-semibold text-danger">{photoError || error?.fieldErrors.photos}</p>
            )}
          </div>
          <FormError error={error} />
          <div className="flex flex-wrap gap-3">
            <button className="btn" disabled={busy !== ""}>{busy === "sending" ? "Sending…" : "Post review"}</button>
            <Link href={`/bookings/${id}`} className="btn btn-plain">Not now</Link>
          </div>
        </form>
      )}
    </div>
  );
}
