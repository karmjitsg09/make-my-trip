"use client";

import { useRouter } from "next/navigation";
import { useState } from "react";
import { toApiError } from "../lib/api";
import { savedKey, toggleSaved, useSaved } from "../lib/saved";
import { useSession } from "../lib/session";
import { showAlert } from "../lib/tracking";
import type { SavedItem } from "../lib/types";

type Props = Pick<SavedItem, "type" | "targetId"> & { name: string; className?: string };

// The heart. A saved hotel or flight shows price drops and changes the recommendations.
export default function SaveButton({ type, targetId, name, className = "" }: Props) {
  const { session } = useSession();
  const router = useRouter();
  const [busy, setBusy] = useState(false);
  const saved = useSaved().some((item) => savedKey(item) === savedKey({ type, targetId }));

  async function press() {
    if (!session) {
      router.push(`/login?next=${encodeURIComponent(window.location.pathname + window.location.search)}`);
      return;
    }
    setBusy(true);
    try {
      await toggleSaved({ type, targetId }, !saved);
    } catch (e) {
      showAlert({ id: `save-${targetId}`, title: `${name} was not changed`, text: toApiError(e).message, href: "/saved", link: "See your saved list" });
    }
    setBusy(false);
  }

  return (
    <button
      type="button"
      disabled={busy}
      aria-pressed={saved}
      aria-label={`Save ${name}`}
      title={saved ? "Remove from saved" : "Save"}
      onClick={press}
      className={`grid size-11 shrink-0 cursor-pointer place-items-center rounded-full border border-line bg-white text-garnet hover:border-garnet disabled:opacity-60 ${className}`}
    >
      <svg viewBox="0 0 24 24" aria-hidden className="size-6" fill={saved ? "currentColor" : "none"} stroke="currentColor" strokeWidth="1.8" strokeLinejoin="round">
        <path d="M12 20.5S3.5 15.6 3.5 9.4A4.6 4.6 0 0 1 12 6.9a4.6 4.6 0 0 1 8.5 2.5c0 6.2-8.5 11.1-8.5 11.1Z" />
      </svg>
    </button>
  );
}
