"use client";

import { useSyncExternalStore } from "react";

// Counts requests that take long. A free server falls asleep when nobody uses it and needs about a minute to start.
const SLOW_MS = 5000;
let slow = 0;
const listeners = new Set<() => void>();

function change(by: number) {
  slow += by;
  listeners.forEach((listener) => listener());
}

// Call this when a request starts. Call the function it gives back when the request ends.
export function watchRequest(): () => void {
  let counted = false;
  const timer = setTimeout(() => {
    counted = true;
    change(1);
  }, SLOW_MS);
  return () => {
    clearTimeout(timer);
    if (counted) change(-1);
  };
}

function subscribe(listener: () => void) {
  listeners.add(listener);
  return () => {
    listeners.delete(listener);
  };
}

export function useServerIsSlow(): boolean {
  return useSyncExternalStore(subscribe, () => slow > 0, () => false);
}
