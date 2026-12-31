"use client";

import { useSyncExternalStore } from "react";
import { api } from "./api";
import { rupees } from "./format";
import { getToken } from "./session";
import { showAlert } from "./tracking";
import type { SavedItem } from "./types";

// The hotels and flights with a heart, shared by the header, the cards and the saved page.
const NOTHING: SavedItem[] = [];
const LAST_PRICES = "travel_saved_prices";

let items = NOTHING;
const listeners = new Set<() => void>();

function subscribe(listener: () => void) {
  listeners.add(listener);
  return () => {
    listeners.delete(listener);
  };
}

export function useSaved(): SavedItem[] {
  return useSyncExternalStore(subscribe, () => items, () => NOTHING);
}

export function savedKey(item: Pick<SavedItem, "type" | "targetId">): string {
  return `${item.type}|${item.targetId}`;
}

// How much cheaper it is than on the day it was saved. 0 when it is not cheaper.
export function priceDrop(item: SavedItem): number {
  return item.priceNow === null ? 0 : Math.max(0, item.savedPrice - item.priceNow);
}

export async function refreshSaved() {
  if (!getToken() && items === NOTHING) return;
  items = getToken() ? await api<SavedItem[]>("/saved") : NOTHING;
  listeners.forEach((listener) => listener());
  if (getToken()) announceDrops();
}

export async function toggleSaved(item: Pick<SavedItem, "type" | "targetId">, save: boolean) {
  await api(`/saved/${item.type}/${encodeURIComponent(item.targetId)}`, save ? "PUT" : "DELETE");
  await refreshSaved();
}

// Tells about each new, lower price once, also when several tabs are open.
function announceDrops() {
  let before: Record<string, number> = {};
  try {
    before = JSON.parse(localStorage.getItem(LAST_PRICES) || "{}");
  } catch {
    // Start again with an empty list.
  }
  const now: Record<string, number> = {};
  for (const item of items) {
    const key = savedKey(item);
    const last = before[key] ?? item.savedPrice;
    now[key] = item.priceNow ?? last;
    if (now[key] < last) {
      showAlert({
        id: `${key}-${now[key]}`,
        title: `Price drop: ${item.title}`,
        text: `Now ${rupees(now[key])}. It was ${rupees(last)}.`,
        href: "/saved",
        link: "See your saved list",
      });
    }
  }
  localStorage.setItem(LAST_PRICES, JSON.stringify(now));
}
